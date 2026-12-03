# Modo desenvolvedor

"Hey Tony, modo desenvolvedor" troca o rosto do Home Control pelo de terminal (verde, de óculos, com código caindo ao fundo) e a personalidade pela de um colega programador. Os comandos da casa continuam valendo. O que a casa não resolve vai para uma IA, e dá para ditar issues.

Para entrar também vale "ativar modo dev" ou "habilita o modo dev". Para sair, diga "Hey Tony, sai do modo desenvolvedor" (ou "cancelar modo dev", "desativa o modo dev") ou desligue em **Configurações → Sistema → Modo desenvolvedor**.

## Perfis: um celular para a casa, outro para programar

Em **Configurações → Conexão → Perfil de uso**, cada celular escolhe o que é:

| Perfil | Home Assistant | Modo desenvolvedor | Transcrição e voz |
|---|---|---|---|
| **Casa** | sim | desligado | Whisper e voz do HA |
| **IA para programar** | **não precisa** | sempre ligado (rosto de terminal) | Whisper **no seu computador**, pela ponte; voz do Android |
| **Casa + IA** (padrão de quem já usava) | sim | por voz: "Hey Tony, modo desenvolvedor" | Whisper e voz do HA |

No perfil **IA**, o celular só precisa da ponte (endereço e chave de pareamento). Para a ponte transcrever, instale uma vez no computador:

```bash
pip install faster-whisper          # depois: python3 tools/ponte-dev/ponte.py --pasta .
```

O modelo padrão é o `small`, bom em português e rápido num computador comum; use `--whisper base` num computador mais fraco. Na primeira vez ele baixa o modelo. O áudio só passa pela memória do computador: não é gravado. No perfil IA continuam valendo os timers ("timer de 25 minutos" serve de pomodoro) e o "boa noite". Luzes, listas, agenda e avisos são da casa e ficam de fora.

## O que dá para falar

| Fala | O que acontece |
|---|---|
| "Por que o detector não me ouviu?", "Como funciona o PlantaEditor?" | A pergunta vai direto para a IA, sem passar pelas luzes nem pelo corretor. Assim, "como eu ligo a luz pela API?" não acende a luz. |
| "Refatora o corretor de texto", "Roda os testes" | Vai para a IA o que a casa não entendeu: timers, listas, tempo, agenda e luzes continuam com a casa. |
| "Anota uma issue: o alarme não para quando eu chamo" | A IA dá título e formato, e a issue fica em Configurações → Sistema → Modo desenvolvedor → Issues ditadas. Dali você pode abrir o formulário do GitHub já preenchido (revise antes de enviar), compartilhar ou apagar. Sem IA, a issue sai como foi ditada. |
| "Abre uma issue" | Ele pergunta qual é o bug, e a fala seguinte vira a issue. "Cancela" desiste. |

As respostas são curtas e faladas com a voz do Home Assistant. Quando a IA devolve uma pergunta, o microfone reabre sozinho. A conversa é lembrada por 10 minutos.

## Para onde vai: três opções

### 1. A sua máquina, com o Claude Code (recomendado, sem custo extra)

Uma ponte pequena roda no seu computador e chama o **Claude Code que já está instalado e logado ali**. A IA enxerga o projeto, lê arquivos e o histórico do git e, se você deixar, edita arquivos. O uso conta na sua assinatura, como quando você usa o Claude Code no terminal. Não precisa de chave de API.

```bash
# no computador, dentro do repositório (Python 3.8+, sem instalar nada)
python3 tools/ponte-dev/ponte.py --pasta .
```

A ponte mostra o endereço (`ip:8787`) e a **chave de pareamento**. No celular, abra Configurações → Sistema → Modo desenvolvedor → **Conectar a: Claude Code na sua máquina**, preencha os dois campos e toque em **Testar a conexão**.

**Permissões**, decididas só no computador (o celular não consegue mudar):

| Nível | Como iniciar | O Claude Code pode |
|---|---|---|
| leitura (padrão) | `--nivel leitura` | ler o projeto e rodar só comandos de leitura (`--permission-mode dontAsk`) |
| edição | `--nivel edicao` | também editar arquivos (`--permission-mode acceptEdits`). Outros comandos, como `git commit` e `push`, continuam negados. |

**Tarefas demoradas:** se o Claude Code não termina em até 50 s, o Tony avisa "Deixa comigo…". Quando a tarefa acabar, ele fala o resultado. A ponte faz uma tarefa por vez e encerra qualquer tarefa que passe de 30 minutos.

**Segurança:**
- Todo pedido precisa da chave de pareamento. Depois de 10 erros em 1 minuto, a ponte pausa.
- A chave fica em `~/.config/home-control-ponte/chave`, fora do repositório. `--nova-chave` troca a chave.
- A ponte escuta só na rede de casa. **Não abra a porta 8787 para a internet.**
- A ponte não registra o conteúdo dos pedidos. O terminal mostra só o começo da frase de cada tarefa.

**Custo:**
- A ponte tira `ANTHROPIC_API_KEY` do ambiente do Claude Code. Com essa variável, o Claude Code usaria a chave e cobraria pela API em vez de usar a assinatura (veja ["Use Claude Code with your Pro or Max plan"](https://support.claude.com/en/articles/11145838-using-claude-code-with-your-pro-or-max-plan)). `--usar-chave-api` repassa a chave, se você quiser.
- A ponte também nunca usa `--bare`, porque esse modo não lê o login da assinatura.
- Hoje, o `claude -p` logado com o plano conta nos limites da assinatura (veja ["Claude Agent SDK and claude -p usage"](https://support.claude.com/articles/15036540)). A Anthropic já anunciou mudanças nessa regra antes; confira o artigo se algo mudar.

**Termos de uso:** a ponte só executa o comando oficial `claude`, que você instalou e no qual entrou com a sua conta, na sua máquina e para o seu uso. Ela nunca lê, guarda nem repassa login ou token do Claude. As regras da Anthropic ([Legal and compliance](https://code.claude.com/docs/en/legal-and-compliance)) dizem que o login da assinatura é para uso individual comum. Elas também não permitem que terceiros ofereçam login do Claude nem encaminhem pedidos de outras pessoas pela assinatura de alguém. Por isso, cada pessoa roda **a própria ponte com o próprio login**. Não compartilhe a sua ponte com outras pessoas.

**Iniciar junto com o computador (Linux, systemd de usuário):**

```ini
# ~/.config/systemd/user/home-control-ponte.service
[Unit]
Description=Ponte do modo desenvolvedor do Home Control

[Service]
WorkingDirectory=%h/projetos/ha_local_assistant
ExecStart=/usr/bin/python3 tools/ponte-dev/ponte.py --pasta .
Restart=on-failure

[Install]
WantedBy=default.target
```

`systemctl --user enable --now home-control-ponte` liga o serviço, e `journalctl --user -u home-control-ponte` mostra a chave e o endereço.

### 2. OpenAI ou compatível (Ollama, LM Studio, OpenRouter…)

Para usar sem o Claude Code. Com **Ollama na rede de casa** é de graça: endereço `http://ip-do-servidor:11434/v1`, modelo `llama3.2` (ou outro instalado) e chave vazia. Os serviços na nuvem cobram pela chave. Nesta opção a IA só conversa: não enxerga o projeto.

### 3. Anthropic com chave de API

Chave do [Claude Console](https://platform.claude.com) e o modelo, por exemplo `claude-haiku-5-5`. **É cobrado à parte da assinatura**, por uso. Também só conversa.

A chave das opções 2 e 3 (e a de pareamento da opção 1) fica cifrada no celular, no Keystore do Android.

## Como funciona por dentro

- `commands/DevMode.kt` (puro): entrar e sair, issues, personalidade, limpeza da fala e memória curta. Testado em `tests/jvm_treino/DevModeTest.kt`.
- `network/AiClient.kt`: os três destinos (ponte, `/chat/completions` e `/messages`).
- `network/HaDirectBackend.kt`: na sessão, a troca de modo vem logo depois do "desfazer"; a issue vem antes dos comandos da casa; a pergunta vai depois de timers, listas, tempo e agenda; o resto vai para a IA no lugar do agente do HA.
- O serviço guarda as issues (`Prefs.devIssues`), troca o rosto (`Prefs.devMode`) e acompanha as tarefas demoradas.
- A ponte (`tools/ponte-dev/ponte.py`) usa só a biblioteca padrão do Python. É testada com um `claude` falso em `tests/ponte/` e, de ponta a ponta com a sessão de voz, em `tests/test_direto.sh`.
