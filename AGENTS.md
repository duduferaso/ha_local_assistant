# Home Control — guia para quem programa

Vale para pessoas e para IAs (Claude Code, Codex, Gemini CLI, Copilot, Cursor…). Leia antes de mudar o código.

O **Home Control** (repositório `ha_local_assistant`) é um assistente de voz em português para o Home Assistant, rodando num celular Android fixo na parede. Ele fala **direto com o Home Assistant** da casa, sem servidor próprio no meio. O plano do projeto está em [`docs/PLANO.md`](docs/PLANO.md); o formato do pacote de configuração e da planta, em [`docs/pacote-configuracao.md`](docs/pacote-configuracao.md). **Os erros da primeira versão e o que impede que voltem estão em [`docs/LICOES.md`](docs/LICOES.md): leia antes de mexer em voz, limiar, reforço ou alarme.**

> Estado: **2.0.0 em construção** (marco M1 do plano). O app veio do Jarvis Home 1.16 e ainda carrega nomes antigos em classes (`JarvisForegroundService`, `JarvisApi`) e no nome das preferências (`"jarvis"`). Trocar esses nomes é tarefa à parte; não misture com outra mudança.

## Comandos

```bash
tools/dev.sh preparar      # baixa Kotlin 1.9.25 e android.jar para .ferramentas/
tools/dev.sh testar        # todos os testes na JVM (o mesmo do CI)
tools/dev.sh compilar      # APK de teste em android/build/ (chave descartável)
tools/dev.sh privacidade   # barra dados de casa, tokens e chaves
```

Ferramentas do sistema (Debian/Ubuntu): `openjdk-21-jdk-headless aapt dalvik-exchange zipalign apksigner python3-aiohttp unzip zip`. O `.devcontainer/` já traz tudo pronto (GitHub Codespaces ou Docker).

## Como um comando de voz anda

```
frase de ativação ──► detector pessoal no celular (Silero VAD + DTW contra os exemplos de voz da casa)
                        │  bipe; o VAD de energia do app decide o fim da fala
                        ▼
     áudio 16 kHz ──WebSocket──► Home Assistant  assist_pipeline/run  stt→stt  (Whisper)
                        ▼  texto
     o APP decide:  desfazer · timers/alarmes · treino intervalado · listas (todo.*) ·
                    previsão (weather.*) · agenda (calendar.*) · correções aprendidas ·
                    luzes (light.* / switch.*)  ──REST──► homeassistant.turn_on/turn_off
                        │  o que sobrar
                        ▼
     Home Assistant  assist_pipeline/run  intent→tts  (agente de conversa do HA)
                        ▼
     resposta falada SEMPRE com o TTS do HA (voz do Android só como reserva)
```

Pontos que importam (cada um tem teste):

- **Detector de fala** (`wakeword/DetectorFala`, puro): Silero v4 ou v6, escolhido em Configurações → Voz. **Cada modelo tem o seu treino, limiar e aprendidos** (v4 em `personal/`, v6 em `personal/v6/`), porque exemplos recortados por um modelo só valem com ele. Se a v6 não carregar, o app volta para o v4 (`Prefs.detectorV6Falhou`). Comparação com gravações da casa: `tests/jvm_pessoal/compara_silero.py` + `ComparaSilero.kt`.
- **Detector pessoal** (`wakeword/`): não há exemplos de fábrica. Sem treino, o detector fica parado e a tela pede o treino ou a importação de um pacote. A decisão fica em `WakeMatch.decide` (pura). Trechos maiores que 1,9 s também são comparados pelo fim (`SegmentEnd`). O limiar automático do treino fica 0,03 abaixo da fala/TV mais parecida e **no máximo 0,20**.
- **Reforço** (exemplos aprendidos no uso, até 10, 15% mais exigentes): só aprende quando a resposta traz `confirms` = true (luz acionada de verdade ou `action_done` do HA). Conversa nunca pode virar exemplo.
- **Frase única × abre o microfone:** "frase de ativação + comando" de uma vez manda o áudio da chamada junto; com pausa, só o que vem depois do bipe. Nunca mande chamada + pausa + comando juntos (o Whisper devolve só a chamada).
- **Sessão** (`network/HaDirectBackend`): STT → tira a chamada do texto (`TextCorrector.stripWakeWord`) → descarta alucinações do Whisper → desfazer → modo desenvolvedor (entrar/sair, issue ditada) → boa noite (hibernar) → timers → treino → listas → previsão → agenda → (modo desenvolvedor: pergunta vai para a IA) → correções aprendidas → corretor → luzes → agente do HA (no modo desenvolvedor com IA, a IA no lugar dele).
- **Luzes:** comando sempre `turn_on`/`turn_off` explícito, nunca `toggle`. A regra do que é luz fica só em `LightCommands.isLight`; a normalização de texto, só em `TextCorrector.normalize`. "Só o nome da luz" e treino sem verbo invertem o estado atual.
- **Planta** (`home/Planta`, `home/FloorPlan`, `home/PlantaStore`): vem do `planta.json` de cada casa; sem planta, a tela mostra só o personagem. As paredes saem dos cômodos (`Planta.paredes`).
- **Editor da planta** (`home/PlantaEditor` puro + `ui/PlantaEditorActivity`/`PlantaEditorView`): cômodos numa grade de 0,5 m (mover, redimensionar pelos cantos, "estender" para cômodo em L), portas com um toque na parede, "sem parede com…" (integrados), pontos de luz arrastáveis e desfazer. Renomear mantém o id do cômodo, para as luzes escolhidas continuarem valendo. Ao salvar, desloca tudo para começar em 0, 0 e descarta portas soltas.
- **Pacote de configuração** (`settings/PacoteConfig` puro + `settings/Backup`): exporta e importa a casa inteira; importa também o pacote do Jarvis Home.
- **Convivência com o Jarvis Home** durante a transição: pausa total (`Prefs.pausedForOther`) e broadcasts `io.github.duduferaso.halocalassistant.PAUSAR` / `br.com.jarvishome.PAUSAR`.
- **Alarme:** o toque se cala 3,5 s quando alguém fala (`AlarmHold`), para a chamada ser reconhecida por cima do bipe.
- **Configurações** (`settings/MenuConfig`, puro): menu de categorias, página por categoria e busca em tudo. Seção nova na tela entra também no `MenuConfig` (o teste `jvm_config` confere os dois lados).
- **Perfis** (`commands/Perfil`, puro): Casa / IA / Casa + IA (`Prefs.perfil`). No perfil **IA** não há Home Assistant: `network/PonteBackend` manda o áudio para a ponte (`/transcrever`, faster-whisper no computador), trata timers, "boa noite" e issue, e o resto vai ao Claude Code (`network/DevConversa`, a mesma conversa do Casa + IA). A resposta sai na voz do Android (exceção à regra da voz do HA: não há HA). `HomeMonitor` não roda nesse perfil.
- **Modo desenvolvedor** (`commands/DevMode` puro, `network/AiClient`, `tools/ponte-dev/ponte.py`): rosto de terminal e personalidade de programador; a IA padrão é o Claude Code da máquina de quem programa, pela ponte (sem chave de API, com a assinatura da pessoa; a ponte nunca toca em credenciais e tira `ANTHROPIC_API_KEY` do ambiente). Permissão decidida na ponte (leitura ou edição), nunca pelo celular. Detalhes em [`docs/modo-desenvolvedor.md`](docs/modo-desenvolvedor.md).
- **Boa noite** (`commands/Hibernate`): "Hey Tony, boa noite" (só a despedida, sem outro comando) responde, e o serviço hiberna depois de falar: repouso (microfone desligado), tela no mínimo (`ScreenRules`, `hibernating`), acorda no horário configurado (`Prefs.hibernateWakeAt`, conferido no `timerLoop`) ou com toque.

## Mapa do código

`android/app/src/main/java/io/github/duduferaso/halocalassistant/`:

| Pacote | Papel |
|---|---|
| `service/` | `JarvisForegroundService` (microfone, estados IDLE → LISTENING → BUSY → RESPONDING, sessões, falas, timers, reforço), `WorkoutCoach`, `AlarmBeeper`, `BootReceiver`, `PauseReceiver` |
| `wakeword/` | `DetectorFala` (modelos do Silero e onde fica o treino de cada um), `PersonalWakeWord` + `PersonalStore` (exemplos do modelo ativo: `files/personal/vozes.tpl` no v4, `files/personal/v6/vozes.tpl` no v6; aprendidos ao lado), `PersonalDetector` (log-mel + DTW, `WakeMatch`, `SegmentEnd`, `TakeTrim`, `PersonalTrainer`) |
| `audio/` | `VoiceActivityDetector` (VAD de energia), `AudioPlayer` |
| `network/` | `HaDirectBackend` (sessão de voz), `PonteBackend` (sessão do perfil IA, sem HA), `DevConversa` (conversa e issue do modo desenvolvedor), `AiClient` (IA do modo desenvolvedor), `MiniWebSocket`, `TextCorrector`, `CommandMatcher`, `JarvisApi` (orquestrador antigo, sem uso: a remover) |
| `commands/` | **Lógica pura, testável na JVM:** `LightCommands`, `Timers`, `AlarmHold`, `ScreenRules`, `Hibernate`, `DevMode`, `Perfil`, `Workout`, `Lists`, `Learning` |
| `home/` | `HomeApi` (REST), `HomeParser`, `HomeModel`, `HomeMonitor`, `FloorPlan`, `Planta`, `PlantaEditor`, `PlantaStore`, `Forecast`, `LightControl` |
| `calendar/` | `CalendarParser`, `CalendarAssistant`, `CalendarModel` |
| `settings/` | `Prefs`, `Backup` (pacote), `PacoteConfig`, `MenuConfig` (categorias, seções e busca da tela de configurações), `Provisioning`, `SecureStore` |
| `ui/` | `MainActivity`, `SettingsActivity`, `FloorPlanView`, `PlantaEditorActivity` + `PlantaEditorView`, `CharacterView`, `VoiceTrainingActivity`, `CommandTrainingActivity`, `AgendaActivity`, `WorkoutActivity` |
| `update/` | `Updater` (GitHub Releases), `UpdateFlow`, `ApkInstaller` |
| `domain/` | `StateBus`, `JLog`, `CommandHistory`, `CrashLog` |

## O que o app usa do Home Assistant

Usuário **sem administrador** com token de longa duração. Só chamadas que um usuário comum pode fazer.

- REST: `GET /api/states`, `GET /api/states/<id>`, `POST /api/services/<domínio>/<serviço>`, `/api/calendars/...`.
- WebSocket `/api/websocket`: `auth`, `assist_pipeline/run`, `config/area_registry/list`, `calendar/event/delete`. Ids crescentes em cada conexão.
- Entidades: `light.*`/`switch.*` (switch só conta se o nome tiver "luz", "lâmpada" ou "ilumina"), `weather.*` (`weather.get_forecasts`), `todo.*`, `calendar.*`, `input_text.jarvis_aviso` (avisos falados; o nome fica assim por compatibilidade).

## Build (sem Gradle)

`android/build.sh`, chamado por `tools/dev.sh compilar`. Regras obrigatórias:

- **Kotlin 1.9.x, nunca 2.x.** A stdlib do 2.x usa `invokedynamic`, que o dalvik-exchange não converte: o app quebra no aparelho (`NoSuchMethodError metafactory`). O `build.sh` barra isso, e também `compareBy(vararg)`, `thenBy` e `nullsFirst/Last` (use `sortedBy`/`sortedByDescending`).
- Compilador com `-Xlambdas=class -Xsam-conversions=class -Xstring-concat=inline`.
- Só arm64 (`jniLibs/arm64-v8a/libsherpa-onnx-jni.so`), Android 8.0+ (minSdk 26), targetSdk 33.
- **Assinatura:** sem `KEYSTORE`, sai um APK de teste com chave descartável. A chave oficial fica só com o mantenedor; versões publicadas saem por `tools/publicar_versao.sh`.

## Testes

`tools/dev.sh testar` roda tudo: unitários (`tests/jvm_*`), atualização (`tests/jvm_update`), a ponte do modo desenvolvedor (`tests/ponte`, com um `claude` falso) e integração com um Home Assistant falso (`tests/mock_ha.py`, aiohttp: REST + WebSocket + `todo` + `get_forecasts`). A planta de teste é genérica (`tests/jvm/PlantaTeste.kt`). Os testes do detector com gravações reais (`tests/jvm_pessoal`) só rodam com `DADOS_VOZ=<pasta>`: gravações de voz nunca entram no repositório.

Todo teste imprime `PASSOU`/`FALHOU` e termina com `TODOS OS TESTES PASSARAM`.

## Regras

- **Português do Brasil** em textos, falas e comentários. Falas curtas e naturais.
- **Lógica nova em código puro** (`commands/` e afins) **com teste junto.** Android só onde precisa.
- **Voz:** toda fala usa a voz do HA (`speakHa`/`voiceFile`). Não crie caminhos de fala paralelos. Única exceção: o perfil IA, que não tem HA (a voz do Android, pelo mesmo `speakHa`/`respond`).
- **Threads** em segundo plano capturam `Throwable`, não só `Exception`.
- **Modo noite:** `Night.isNight`, volume por `Night.volume(prefs)`. Timers e alarmes pedidos falam sempre.
- **Privacidade:** nada de token, `.jks`, `provision.json`, `.env`, exemplos de voz, planta ou pacote de uma casa, endereços da rede, e-mails ou nomes de pessoas. `tools/dev.sh privacidade` barra o push (instale o gancho: `tools/checar_privacidade.sh --instalar`). Palavras só suas vão em `.privacidade-local` (fora do Git).
- **Fluxo:** branch → PR → CI verde → revisão do mantenedor. Ninguém faz push direto na `main`.
- **IA:** opcional. Diga no PR que usou; quem abre o PR responde pelo código. Chaves de IA ficam na sua máquina, nunca no repositório.
- **Commits** em português, explicando o porquê.
- **Todo bug corrigido ganha um teste** que falharia sem a correção (veja `docs/LICOES.md`). Uma mudança por PR.
- **Não afirme como o código funciona sem conferir:** cite o arquivo e a linha.
