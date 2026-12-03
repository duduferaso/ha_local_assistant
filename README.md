# Home Control (ha_local_assistant)

Assistente de voz em português num celular Android: na parede, para controlar a casa pelo [Home Assistant](https://www.home-assistant.io/); na mesa, para programar falando com o Claude Code do seu computador; ou os dois.

> **Em construção (2.0.0-alfa).** O projeto está sendo aberto a partir de um app que já roda numa casa de verdade. O primeiro lançamento estável será a 2.0.0. Plano: [`docs/PLANO.md`](docs/PLANO.md).

📖 **[Manual de uso](docs/MANUAL.md)**: primeiros passos, cada configuração, tudo o que dá para pedir por voz e problemas comuns.

## O que ele faz

**Em casa** (perfil *Casa*)
- **"Hey Tony" treinado com a voz de quem mora na casa.** Funciona com sotaque, de longe e com a TV ligada. Dá para escolher o detector de fala (Silero v4 ou v6, cada um com o seu treino).
- **Comandos rápidos resolvidos no próprio celular:** luzes, timers e alarmes, listas, previsão do tempo, agenda, treino físico e "boa noite" (hiberna até a hora de acordar). O resto vai para o agente de conversa do HA.
- **Tela de parede:** personagem animado e a planta da sua casa em 3D, montada no próprio app. Tocar no cômodo acende a luz.
- **Avisos falados** vindos das automações do Home Assistant.
- **Tudo local:** o áudio só vai para o seu Home Assistant. Nenhuma telemetria.

**Para programar** (perfil *IA*, ou *Casa + IA* trocando por voz)
- **Modo desenvolvedor:** rosto de terminal e personalidade de colega programador. Você fala e o **Claude Code do seu computador** responde por voz, enxergando o projeto. Funciona por uma ponte pequena, [`tools/ponte-dev`](tools/ponte-dev/ponte.py), usa a sua assinatura e não precisa de chave de API.
- **Sem Home Assistant:** no perfil IA, a ponte também faz a transcrição (Whisper no computador).
- **Issues ditadas:** "Hey Tony, anota uma issue: …" deixa a issue pronta para abrir no GitHub.

**Do seu jeito**
- **Perfis:** um celular para a casa, outro para programar, ou um só para os dois.
- **Configurações organizadas** em 5 categorias, com busca que entende sinônimos.
- **Seus dados ficam com você:** um pacote de configuração leva voz, planta e ajustes para outro aparelho.

## Requisitos

- Celular **Android 8.0 ou mais novo, com processador de 64 bits (arm64)**.
- **Para a casa:** Home Assistant com um assistente de voz (STT como o faster-whisper, TTS como o Piper, e o agente de conversa), mais um usuário **sem administrador** com um token de longa duração.
- **Para programar:** um computador com Python 3.8+ e o [Claude Code](https://code.claude.com) instalado e logado. Sem Home Assistant, instale também `pip install faster-whisper`.

## Instalar (pré-versão)

1. **[Baixe a última versão](https://github.com/duduferaso/ha_local_assistant/releases/latest)**: no celular, toque no arquivo `HomeControl-…apk` e abra. É o instalador; na primeira vez o Android pede para permitir a instalação desta origem. Todas as versões ficam na [página de versões](https://github.com/duduferaso/ha_local_assistant/releases), com o SHA-256 de cada APK.
2. Abra o app e toque na engrenagem. Em **Conexão → Perfil de uso**, escolha *Casa*, *IA* ou *Casa + IA*.
3. **Casa:** em **Conexão → Home Assistant**, informe o endereço e o token. **IA:** rode a ponte no computador e preencha **Sistema → Modo desenvolvedor**.
4. Em **Voz**, treine o "Hey Tony" com a voz de cada pessoa, de onde vocês costumam chamar. Quem vem do Jarvis Home pode usar **Sistema → Pacote de configuração → Importar**.

O passo a passo completo está no [manual](docs/MANUAL.md#1-primeiros-passos). As próximas versões chegam pelo próprio app (**Sistema → Atualizações**).

## Documentação

| Para | Leia |
|---|---|
| Usar o app | [`docs/MANUAL.md`](docs/MANUAL.md) |
| Modo desenvolvedor e a ponte (custos, segurança, termos) | [`docs/modo-desenvolvedor.md`](docs/modo-desenvolvedor.md) |
| Formato do pacote de configuração e da planta | [`docs/pacote-configuracao.md`](docs/pacote-configuracao.md) |
| Programar no projeto | [`AGENTS.md`](AGENTS.md), [`CONTRIBUTING.md`](CONTRIBUTING.md) |
| Erros já cometidos e o que impede que voltem | [`docs/LICOES.md`](docs/LICOES.md) |

## Contribuir

Veja [`CONTRIBUTING.md`](CONTRIBUTING.md) e o guia para quem programa, [`AGENTS.md`](AGENTS.md). Em resumo: `tools/dev.sh testar`, `tools/dev.sh privacidade`, PR. Dá para programar com a sua IA preferida, se quiser.

Falhas de segurança: [`SECURITY.md`](SECURITY.md).

## Licença

[Apache-2.0](LICENSE). Componentes de terceiros em [`NOTICE`](NOTICE).
