#!/usr/bin/env python3
"""Ponte do modo desenvolvedor do Home Control.

Roda no computador de quem programa e deixa o Home Control (o celular na parede) conversar por voz
com o Claude Code instalado e logado nesta máquina. Usa o próprio comando `claude` (o oficial), com
a sua assinatura: a ponte nunca lê, guarda nem repassa login ou token do Claude, e não usa chave de API.

Uso:
    python3 tools/ponte-dev/ponte.py --pasta ~/projetos/ha_local_assistant
    python3 tools/ponte-dev/ponte.py --pasta . --nivel edicao     # deixa o Claude Code editar arquivos

Níveis de permissão (decididos aqui, nunca pelo celular):
    leitura (padrão)  o Claude Code lê o projeto e roda só comandos de leitura (--permission-mode dontAsk)
    edicao            também edita arquivos (--permission-mode acceptEdits); outros comandos continuam negados

Perfil IA do Home Control (sem Home Assistant): a ponte também transcreve a fala com o Whisper deste
computador. Para isso, instale uma vez:  pip install faster-whisper   (modelo padrão: small; --whisper base
para um computador mais fraco). Sem ele, a ponte funciona para o perfil Casa + IA, que usa o Whisper do HA.

Segurança: a ponte escuta na rede de casa e exige a chave de pareamento em todo pedido. Não abra a
porta para a internet. A chave fica em ~/.config/home-control-ponte/chave (fora do repositório).

Só biblioteca padrão do Python 3.8+. Detalhes em docs/modo-desenvolvedor.md.
"""
import argparse
import hmac
import json
import os
import secrets
import shutil
import socket
import subprocess
import sys
import threading
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

VERSAO = "1"
MAX_CORPO = 16 * 1024
MAX_AUDIO = 2 * 1024 * 1024         # ~65 s de PCM 16 bits a 16 kHz
MAX_TEXTO = 4000
TEMPO_MAX_TAREFA = 30 * 60          # segundos: depois disso a tarefa é encerrada
GUARDAR_TAREFAS = 60 * 60           # segundos: tarefas prontas somem depois de 1 h

PERSONALIDADE_PADRAO = (
    "Você está sendo usado por voz, pelo assistente de parede da casa (Home Control), no modo desenvolvedor. "
    "Responda em português do Brasil, em no máximo 4 frases curtas, sem Markdown, listas ou blocos de código, "
    "porque a resposta vai ser falada em voz alta. Se mudar arquivos, diga em uma frase o que mudou e onde."
)

NIVEIS = {
    "leitura": ["--permission-mode", "dontAsk"],
    "edicao": ["--permission-mode", "acceptEdits"],
}


def caminho_chave():
    base = Path(os.environ.get("XDG_CONFIG_HOME", Path.home() / ".config"))
    return base / "home-control-ponte" / "chave"


def carregar_chave(arquivo, nova=False):
    """Lê a chave de pareamento; cria uma (24 caracteres) na primeira vez ou com --nova-chave."""
    arquivo = Path(arquivo)
    if arquivo.exists() and not nova:
        chave = arquivo.read_text(encoding="utf-8").strip()
        if len(chave) >= 16:
            return chave
    arquivo.parent.mkdir(parents=True, exist_ok=True)
    chave = secrets.token_urlsafe(18)
    arquivo.write_text(chave + "\n", encoding="utf-8")
    try:
        os.chmod(arquivo, 0o600)
    except OSError:
        pass
    return chave


def ips_locais():
    """Endereços desta máquina na rede de casa (para digitar no celular)."""
    ips = set()
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("192.0.2.1", 1))      # endereço de documentação; UDP não envia nada: só descobre a interface de saída
        ips.add(s.getsockname()[0])
        s.close()
    except OSError:
        pass
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            ips.add(info[4][0])
    except OSError:
        pass
    return sorted(ip for ip in ips if not ip.startswith("127."))


def ambiente_sem_chave_api(usar_chave_api):
    """Ambiente do `claude` sem ANTHROPIC_API_KEY: com ela, o Claude Code cobraria pela API em vez de usar a assinatura."""
    env = dict(os.environ)
    if not usar_chave_api:
        env.pop("ANTHROPIC_API_KEY", None)
    return env


def montar_comando(claude, texto, nivel, sessao=None, personalidade=None):
    cmd = [claude, "-p", texto, "--output-format", "json",
           "--append-system-prompt", personalidade or PERSONALIDADE_PADRAO] + NIVEIS[nivel]
    if sessao:
        cmd += ["--resume", sessao]
    return cmd


def ler_saida(codigo, saida, erro):
    """Converte a saída do `claude -p --output-format json` em (estado, resposta, sessao)."""
    try:
        o = json.loads(saida.strip().splitlines()[-1] if saida.strip() else "{}")
    except (ValueError, IndexError):
        o = {}
    resposta = str(o.get("result") or "").strip()
    sessao = o.get("session_id")
    if codigo == 0 and not o.get("is_error") and resposta:
        return "pronto", resposta, sessao
    msg = resposta or (erro.strip().splitlines()[-1] if erro.strip() else "") or f"o Claude Code terminou com código {codigo}"
    return "erro", msg[:400], sessao


def transcritor_whisper(modelo):
    """Transcrição com faster-whisper (se instalado). Devolve (função, descrição) ou (None, motivo)."""
    try:
        from faster_whisper import WhisperModel
        import numpy as np
    except ImportError:
        return None, "faster-whisper não instalado (pip install faster-whisper)"
    m = WhisperModel(modelo, device="cpu", compute_type="int8")
    trava = threading.Lock()

    def transcrever(pcm):
        a = np.frombuffer(pcm, dtype="<i2").astype(np.float32) / 32768
        with trava:   # um áudio por vez no mesmo modelo
            segs, _ = m.transcribe(a, language="pt", beam_size=1, vad_filter=False, initial_prompt="Hey Tony.")
            return " ".join(s.text.strip() for s in segs).strip()
    return transcrever, f"faster-whisper {modelo}"


def transcritor_falso(arquivo):
    """Só para testes: devolve o texto que estiver no arquivo (como o Whisper falso do HA de teste)."""
    def transcrever(pcm):
        return Path(arquivo).read_text(encoding="utf-8").strip()
    return transcrever, "falso (testes)"


class Tarefa:
    def __init__(self, texto):
        self.id = uuid.uuid4().hex[:12]
        self.texto = texto
        self.estado = "trabalhando"
        self.resposta = ""
        self.sessao = None
        self.inicio = time.time()
        self.fim = None
        self.pronta = threading.Event()

    def json(self):
        o = {"id": self.id, "estado": self.estado}
        if self.estado != "trabalhando":
            o["resposta"] = self.resposta
            if self.sessao:
                o["sessao"] = self.sessao
        return o


class Ponte:
    def __init__(self, pasta, nivel, chave, claude="claude", usar_chave_api=False, espera_max=50,
                 transcritor=None, transcricao="sem transcrição"):
        self.pasta = str(Path(pasta).expanduser().resolve())
        self.nivel = nivel
        self.chave = chave
        self.claude = claude
        self.usar_chave_api = usar_chave_api
        self.espera_max = espera_max
        self.transcritor = transcritor
        self.transcricao = transcricao
        self.tarefas = {}
        self.trava = threading.Lock()
        self.falhas = []            # horários de chaves erradas (freio contra adivinhação)

    # ---- autenticação
    def autorizado(self, cabecalho):
        agora = time.time()
        with self.trava:
            self.falhas = [t for t in self.falhas if agora - t < 60]
            if len(self.falhas) >= 10:
                return None             # muitas tentativas: pausa de 1 minuto
        dado = (cabecalho or "").strip()
        if dado.startswith("Bearer "):
            dado = dado[len("Bearer "):].strip()
        ok = hmac.compare_digest(dado.encode(), self.chave.encode())
        if not ok:
            with self.trava:
                self.falhas.append(agora)
        return ok

    # ---- tarefas
    def ocupada(self):
        with self.trava:
            return next((t for t in self.tarefas.values() if t.estado == "trabalhando"), None)

    def limpar_antigas(self):
        agora = time.time()
        with self.trava:
            for k in [k for k, t in self.tarefas.items() if t.fim and agora - t.fim > GUARDAR_TAREFAS]:
                del self.tarefas[k]

    def iniciar(self, texto, sessao=None, personalidade=None):
        t = Tarefa(texto)
        with self.trava:
            self.tarefas[t.id] = t
        threading.Thread(target=self._rodar, args=(t, sessao, personalidade), daemon=True).start()
        return t

    def _rodar(self, t, sessao, personalidade):
        cmd = montar_comando(self.claude, t.texto, self.nivel, sessao, personalidade)
        try:
            p = subprocess.run(cmd, cwd=self.pasta, env=ambiente_sem_chave_api(self.usar_chave_api),
                               capture_output=True, text=True, encoding="utf-8", errors="replace",
                               timeout=TEMPO_MAX_TAREFA, stdin=subprocess.DEVNULL)
            t.estado, t.resposta, t.sessao = ler_saida(p.returncode, p.stdout, p.stderr)
        except subprocess.TimeoutExpired:
            t.estado, t.resposta = "erro", "a tarefa passou de 30 minutos e foi encerrada"
        except FileNotFoundError:
            t.estado, t.resposta = "erro", f"não achei o comando '{self.claude}': instale o Claude Code nesta máquina"
        except Exception as e:  # noqa: BLE001 - a ponte não pode cair por uma tarefa
            t.estado, t.resposta = "erro", f"falha ao rodar o Claude Code: {e}"
        t.fim = time.time()
        t.pronta.set()
        print(f"[ponte] tarefa {t.id}: {t.estado} em {t.fim - t.inicio:.0f} s", flush=True)

    def versao_claude(self):
        try:
            p = subprocess.run([self.claude, "--version"], capture_output=True, text=True, timeout=15,
                               env=ambiente_sem_chave_api(self.usar_chave_api), stdin=subprocess.DEVNULL)
            return (p.stdout or p.stderr).strip().splitlines()[0][:60] if (p.stdout or p.stderr).strip() else ""
        except Exception:  # noqa: BLE001
            return ""


def criar_handler(ponte):
    class Handler(BaseHTTPRequestHandler):
        server_version = "HomeControlPonte/" + VERSAO

        def log_message(self, fmt, *args):   # não registra o conteúdo dos pedidos
            pass

        def responder(self, codigo, obj):
            dado = json.dumps(obj, ensure_ascii=False).encode("utf-8")
            self.send_response(codigo)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(dado)))
            self.end_headers()
            self.wfile.write(dado)

        def checar(self):
            ok = ponte.autorizado(self.headers.get("Authorization"))
            if ok is None:
                self.responder(429, {"erro": "muitas tentativas com chave errada; espere 1 minuto"})
                return False
            if not ok:
                self.responder(401, {"erro": "chave de pareamento errada"})
                return False
            return True

        def do_GET(self):
            if not self.checar():
                return
            ponte.limpar_antigas()
            if self.path == "/saude":
                self.responder(200, {"ok": True, "versao": VERSAO, "projeto": Path(ponte.pasta).name,
                                     "nivel": ponte.nivel, "claude": ponte.versao_claude(),
                                     "transcricao": ponte.transcricao if ponte.transcritor else "",
                                     "chave_api_no_ambiente": "ANTHROPIC_API_KEY" in os.environ and not ponte.usar_chave_api})
            elif self.path.startswith("/tarefa/"):
                t = ponte.tarefas.get(self.path[len("/tarefa/"):])
                if t is None:
                    self.responder(404, {"erro": "tarefa não encontrada"})
                else:
                    self.responder(200, t.json())
            else:
                self.responder(404, {"erro": "caminho desconhecido"})

        def do_POST(self):
            if not self.checar():
                return
            if self.path == "/transcrever":
                self.transcrever()
                return
            if self.path != "/perguntar":
                self.responder(404, {"erro": "caminho desconhecido"})
                return
            try:
                tamanho = int(self.headers.get("Content-Length") or 0)
            except ValueError:
                tamanho = 0
            if tamanho <= 0 or tamanho > MAX_CORPO:
                self.responder(400, {"erro": "pedido vazio ou grande demais"})
                return
            try:
                o = json.loads(self.rfile.read(tamanho).decode("utf-8"))
            except (ValueError, UnicodeDecodeError):
                self.responder(400, {"erro": "JSON inválido"})
                return
            texto = str(o.get("texto") or "").strip()[:MAX_TEXTO]
            if not texto:
                self.responder(400, {"erro": "faltou o texto"})
                return
            atual = ponte.ocupada()
            if atual is not None:
                self.responder(409, {"erro": "ainda trabalhando na tarefa anterior", "id": atual.id})
                return
            sessao = str(o.get("sessao") or "").strip() or None
            if sessao and not all(c.isalnum() or c == "-" for c in sessao):
                sessao = None
            personalidade = str(o.get("personalidade") or "").strip()[:2000] or None
            try:
                espera = max(0, min(int(o["espera"] if o.get("espera") is not None else 20), ponte.espera_max))
            except (TypeError, ValueError):
                espera = 20
            t = ponte.iniciar(texto, sessao, personalidade)
            print(f"[ponte] tarefa {t.id}: “{texto[:80]}”", flush=True)
            t.pronta.wait(espera)
            self.responder(200, t.json())

        def transcrever(self):
            """Perfil IA: PCM 16 bits, 16 kHz, mono → {"texto": "..."} (o áudio não é guardado)."""
            if ponte.transcritor is None:
                self.responder(501, {"erro": "a ponte não tem transcrição: " + ponte.transcricao})
                return
            try:
                tamanho = int(self.headers.get("Content-Length") or 0)
            except ValueError:
                tamanho = 0
            if tamanho <= 0 or tamanho > MAX_AUDIO or tamanho % 2:
                self.responder(400, {"erro": "áudio vazio, grande demais ou fora do formato (PCM 16 bits)"})
                return
            pcm = self.rfile.read(tamanho)
            t0 = time.time()
            try:
                texto = ponte.transcritor(pcm)
            except Exception as e:  # noqa: BLE001
                self.responder(500, {"erro": f"falha na transcrição: {e}"})
                return
            print(f"[ponte] transcrição de {tamanho / 32000:.1f} s em {time.time() - t0:.1f} s", flush=True)
            self.responder(200, {"texto": texto})

    return Handler


def main(argv=None):
    ap = argparse.ArgumentParser(description="Ponte do modo desenvolvedor do Home Control (voz → Claude Code).")
    ap.add_argument("--pasta", default=".", help="pasta do projeto onde o Claude Code trabalha (padrão: a atual)")
    ap.add_argument("--nivel", choices=sorted(NIVEIS), default="leitura", help="permissão do Claude Code (padrão: leitura)")
    ap.add_argument("--porta", type=int, default=8787)
    ap.add_argument("--endereco", default="0.0.0.0", help="interface onde escutar (padrão: toda a rede de casa)")
    ap.add_argument("--claude", default="claude", help="comando do Claude Code (padrão: claude)")
    ap.add_argument("--espera-max", type=int, default=50,
                    help="segundos que um pedido espera a resposta antes de virar tarefa (padrão: 50)")
    ap.add_argument("--whisper", default="small", help="modelo do Whisper para o perfil IA (tiny, base, small, medium…; padrão: small)")
    ap.add_argument("--sem-transcricao", action="store_true", help="não carrega o Whisper (só o perfil Casa + IA)")
    ap.add_argument("--texto-falso", help=argparse.SUPPRESS)
    ap.add_argument("--chave-arquivo", default=str(caminho_chave()), help=argparse.SUPPRESS)
    ap.add_argument("--nova-chave", action="store_true", help="troca a chave de pareamento")
    ap.add_argument("--usar-chave-api", action="store_true",
                    help="repassa ANTHROPIC_API_KEY ao Claude Code (cobra pela API; o padrão é usar a assinatura)")
    a = ap.parse_args(argv)

    if not Path(a.pasta).expanduser().is_dir():
        sys.exit(f"Pasta não encontrada: {a.pasta}")
    if shutil.which(a.claude) is None and not Path(a.claude).exists():
        print(f"Aviso: não achei o comando '{a.claude}'. Instale o Claude Code e faça login antes de usar.", flush=True)
    chave = carregar_chave(a.chave_arquivo, a.nova_chave)
    if a.texto_falso:
        transcritor, transcricao = transcritor_falso(a.texto_falso)
    elif a.sem_transcricao:
        transcritor, transcricao = None, "desligada (--sem-transcricao)"
    else:
        print(f"Carregando o Whisper ({a.whisper})…", flush=True)
        try:
            transcritor, transcricao = transcritor_whisper(a.whisper)
        except Exception as e:  # noqa: BLE001 - modelo que não baixa não pode impedir o resto da ponte
            transcritor, transcricao = None, f"o Whisper não carregou: {e}"
    ponte = Ponte(a.pasta, a.nivel, chave, a.claude, a.usar_chave_api, max(0, a.espera_max), transcritor, transcricao)
    servidor = ThreadingHTTPServer((a.endereco, a.porta), criar_handler(ponte))

    print("Ponte do modo desenvolvedor do Home Control", flush=True)
    print(f"  Projeto: {ponte.pasta}  (nível: {a.nivel})")
    print(f"  Transcrição (perfil IA): {transcricao if transcritor else 'não — ' + transcricao}")
    ips = ips_locais() or ["<ip-desta-máquina>"]
    print("  No Home Control: Configurações → Sistema → Modo desenvolvedor → Máquina do desenvolvedor")
    for ip in ips:
        print(f"    Endereço: {ip}:{a.porta}")
    print(f"    Chave de pareamento: {chave}")
    if "ANTHROPIC_API_KEY" in os.environ:
        print("  ANTHROPIC_API_KEY está definida nesta máquina: " +
              ("a ponte vai REPASSAR (uso cobrado pela API)." if a.usar_chave_api else
               "a ponte NÃO repassa, para o Claude Code usar a sua assinatura."))
    print("  Não abra esta porta para a internet. Ctrl+C para parar.", flush=True)
    try:
        servidor.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        servidor.server_close()


if __name__ == "__main__":
    main()
