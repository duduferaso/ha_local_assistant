#!/usr/bin/env python3
"""Testes da ponte do modo desenvolvedor (tools/ponte-dev/ponte.py) com um `claude` falso."""
import json
import os
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer
from pathlib import Path

AQUI = Path(__file__).resolve().parent
sys.path.insert(0, str(AQUI.parent.parent / "tools" / "ponte-dev"))
import ponte  # noqa: E402

FALHAS = 0


def ok(c, m):
    global FALHAS
    if not c:
        FALHAS += 1
    print(("PASSOU " if c else "FALHOU ") + m, flush=True)


def subir(nivel="leitura", usar_chave_api=False):
    p = ponte.Ponte(str(AQUI), nivel, "chave-de-teste-1234567890", str(AQUI / "claude_falso.py"), usar_chave_api)
    s = ThreadingHTTPServer(("127.0.0.1", 0), ponte.criar_handler(p))
    threading.Thread(target=s.serve_forever, daemon=True).start()
    return p, s, f"http://127.0.0.1:{s.server_address[1]}"


def pedir(url, metodo="GET", corpo=None, chave="chave-de-teste-1234567890", bruto=None):
    dados = bruto if bruto is not None else (json.dumps(corpo).encode() if corpo is not None else None)
    r = urllib.request.Request(url, data=dados, method=metodo)
    if chave is not None:
        r.add_header("Authorization", "Bearer " + chave)
    if dados is not None:
        r.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(r, timeout=20) as resp:
            return resp.status, json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode() or "{}")


def main():
    os.environ["ANTHROPIC_API_KEY"] = "sk-ant-falsa"     # a ponte não pode repassar por padrão
    p, s, base = subir()

    # ---- chave
    c, o = pedir(base + "/saude", chave=None)
    ok(c == 401, "sem chave: 401")
    c, o = pedir(base + "/saude", chave="errada")
    ok(c == 401, "chave errada: 401")
    c, o = pedir(base + "/saude")
    ok(c == 200 and o["ok"] and o["nivel"] == "leitura" and o["projeto"] == "ponte", "saúde com a chave certa")
    ok(o["claude"].startswith("9.9.9"), "mostra a versão do Claude Code")
    ok(o["chave_api_no_ambiente"] is True, "avisa que há ANTHROPIC_API_KEY na máquina")

    # ---- perguntar
    c, o = pedir(base + "/perguntar", "POST", {"texto": "o que faz o PlantaEditor?"})
    ok(c == 200 and o["estado"] == "pronto", "pergunta rápida volta pronta")
    ok("o que faz o PlantaEditor?" in o["resposta"], "a pergunta chega ao Claude Code")
    ok("modo=dontAsk" in o["resposta"], "nível leitura: --permission-mode dontAsk")
    ok("chave_api=nao" in o["resposta"], "não repassa ANTHROPIC_API_KEY (usa a assinatura)")
    ok("pasta=ponte" in o["resposta"], "roda dentro da pasta do projeto")
    ok(o.get("sessao") == "sessao-abc-123", "devolve a sessão para continuar a conversa")
    c, o = pedir(base + "/perguntar", "POST", {"texto": "e agora?", "sessao": "sessao-abc-123"})
    ok("sessao=sessao-abc-123" in o["resposta"], "continua a mesma sessão (--resume)")
    c, o = pedir(base + "/perguntar", "POST", {"texto": "oi", "sessao": "x; rm -rf /"})
    ok("sessao=nova" in o["resposta"], "sessão com caracteres estranhos é ignorada")
    c, o = pedir(base + "/perguntar", "POST", {"texto": "oi", "personalidade": "Fale como pirata."})
    ok("pers=17" in o["resposta"], "personalidade do celular vai como --append-system-prompt")
    c, o = pedir(base + "/perguntar", "POST", {"texto": "oi"})
    ok("pers=%d" % len(ponte.PERSONALIDADE_PADRAO) in o["resposta"], "sem personalidade, usa a padrão")

    # ---- tarefa demorada
    c, o = pedir(base + "/perguntar", "POST", {"texto": "isso demora", "espera": 0})
    ok(c == 200 and o["estado"] == "trabalhando" and o.get("id"), "tarefa demorada devolve o id")
    tid = o["id"]
    c, o2 = pedir(base + "/perguntar", "POST", {"texto": "outra"})
    ok(c == 409 and o2.get("id") == tid, "uma tarefa por vez: 409 com o id da atual")
    c, o3 = pedir(base + "/tarefa/" + tid)
    ok(o3["estado"] == "trabalhando" and "resposta" not in o3, "ainda trabalhando")
    for _ in range(40):
        time.sleep(0.2)
        c, o3 = pedir(base + "/tarefa/" + tid)
        if o3["estado"] != "trabalhando":
            break
    ok(o3["estado"] == "pronto" and "isso demora" in o3["resposta"], "tarefa termina e a resposta fica guardada")
    c, o4 = pedir(base + "/tarefa/naoexiste")
    ok(c == 404, "tarefa desconhecida: 404")

    # ---- erros
    c, o = pedir(base + "/perguntar", "POST", {"texto": "quebra"})
    ok(o["estado"] == "erro" and "login" in o["resposta"], "erro do Claude Code (sem login) volta como erro")
    c, o = pedir(base + "/perguntar", "POST", {"texto": ""})
    ok(c == 400, "texto vazio: 400")
    c, o = pedir(base + "/perguntar", "POST", bruto=b"x" * (ponte.MAX_CORPO + 1))
    ok(c == 400, "pedido grande demais: 400")
    c, o = pedir(base + "/perguntar", "POST", bruto=b"{nao e json")
    ok(c == 400, "JSON inválido: 400")
    c, o = pedir(base + "/qualquer")
    ok(c == 404, "caminho desconhecido: 404")
    s.shutdown()

    # ---- nível edição e chave de API só com opção
    p2, s2, base2 = subir("edicao", usar_chave_api=True)
    c, o = pedir(base2 + "/perguntar", "POST", {"texto": "corrige o teste"})
    ok("modo=acceptEdits" in o["resposta"], "nível edição: --permission-mode acceptEdits")
    ok("chave_api=sim" in o["resposta"], "--usar-chave-api repassa a chave (escolha explícita)")
    # freio contra adivinhar a chave
    for _ in range(10):
        pedir(base2 + "/saude", chave="errada")
    c, o = pedir(base2 + "/saude")
    ok(c == 429, "10 chaves erradas em 1 minuto: pausa (429)")
    s2.shutdown()

    # ---- transcrição (perfil IA, sem Home Assistant)
    p3 = ponte.Ponte(str(AQUI), "leitura", "chave-de-teste-1234567890", str(AQUI / "claude_falso.py"),
                     transcritor=lambda pcm: f"recebi {len(pcm)} bytes", transcricao="falso")
    s3 = ThreadingHTTPServer(("127.0.0.1", 0), ponte.criar_handler(p3))
    threading.Thread(target=s3.serve_forever, daemon=True).start()
    base3 = f"http://127.0.0.1:{s3.server_address[1]}"
    pcm = b"\x01\x00" * 16000
    c, o = pedir(base3 + "/transcrever", "POST", bruto=pcm)
    ok(c == 200 and o["texto"] == "recebi 32000 bytes", "transcreve o áudio inteiro")
    c, o = pedir(base3 + "/transcrever", "POST", bruto=pcm, chave="errada")
    ok(c == 401, "transcrição também exige a chave")
    c, o = pedir(base3 + "/transcrever", "POST", bruto=b"\x01\x00\x02")
    ok(c == 400, "áudio fora do formato (bytes ímpares): 400")
    try:
        c, o = pedir(base3 + "/transcrever", "POST", bruto=b"\x00" * (ponte.MAX_AUDIO + 2))
    except urllib.error.URLError:
        c = 400   # a ponte recusa sem ler os 2 MB e fecha a conexão: também é recusa
    ok(c == 400, "áudio grande demais: recusado")
    c, o = pedir(base3 + "/saude")
    ok(o.get("transcricao") == "falso", "saúde diz qual transcrição a ponte tem")
    s3.shutdown()
    p4, s4, base4 = subir()
    c, o = pedir(base4 + "/transcrever", "POST", bruto=pcm)
    ok(c == 501 and "transcrição" in o["erro"], "sem Whisper instalado: 501 com a explicação")
    c, o = pedir(base4 + "/saude")
    ok(o.get("transcricao") == "", "saúde sem transcrição")
    s4.shutdown()
    with tempfile.TemporaryDirectory() as d:
        arq = Path(d) / "t.txt"; arq.write_text("Hey Tony, roda os testes.", encoding="utf-8")
        f, desc = ponte.transcritor_falso(str(arq))
        ok(f(b"") == "Hey Tony, roda os testes." and desc.startswith("falso"), "transcritor falso dos testes lê o arquivo")
    try:
        import faster_whisper  # noqa: F401
        tem = True
    except ImportError:
        tem = False
    if not tem:
        f, desc = ponte.transcritor_whisper("tiny")
        ok(f is None and "pip install faster-whisper" in desc, "sem faster-whisper: diz como instalar")

    # ---- chave de pareamento
    with tempfile.TemporaryDirectory() as d:
        arq = Path(d) / "sub" / "chave"
        k1 = ponte.carregar_chave(arq)
        ok(len(k1) >= 20 and arq.exists(), "cria a chave na primeira vez")
        ok(ponte.carregar_chave(arq) == k1, "reaproveita a mesma chave")
        ok(ponte.carregar_chave(arq, nova=True) != k1, "--nova-chave troca")
        if os.name == "posix":
            ok((arq.stat().st_mode & 0o777) == 0o600, "arquivo da chave só para o dono (600)")

    # ---- leitura da saída
    ok(ponte.ler_saida(0, '{"result":"oi","session_id":"s1","is_error":false}', "") == ("pronto", "oi", "s1"), "lê a saída JSON")
    ok(ponte.ler_saida(1, "", "Error: boom\n")[0:2] == ("erro", "Error: boom"), "sem JSON, usa o erro")
    cmd = ponte.montar_comando("claude", "oi", "leitura", "s1")
    ok(cmd[:3] == ["claude", "-p", "oi"] and "--bare" not in cmd and cmd[-2:] == ["--resume", "s1"],
       "comando sem --bare (o --bare ignora a assinatura)")

    print("TODOS OS TESTES PASSARAM" if FALHAS == 0 else f"{FALHAS} FALHARAM")


if __name__ == "__main__":
    main()
