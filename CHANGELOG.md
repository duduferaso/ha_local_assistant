# Mudanças

O formato segue [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/). Versões: `MAIOR.MENOR.CORREÇÃO`; pré-versões com `-alfa.N`.

## [Não publicado] — 2.0.0

Primeiro lançamento aberto: o Jarvis Home 1.16 virando Home Control.

### Corrigido
- Microfone aberto com o assistente desligado: um toque simples no rosto religava o assistente de vez. Agora só "toque e segure" (ou a chave) liga. Com "Ativar por voz" desligado, o microfone fica fechado e só abre ao tocar no rosto.

### Adicionado
- Perfis de uso (Configurações → Conexão → Perfil): Casa, IA para programar ou Casa + IA. No perfil IA o app funciona sem Home Assistant: a ponte do computador transcreve com o Whisper (`pip install faster-whisper`) e o Claude Code responde, com a voz do Android. Dá para ter um celular para a casa e outro para programar.
- Seletor do detector de fala em Configurações → Voz: Silero v4 (o de sempre) ou v6 (melhor com barulho e com menos risco de ativar sozinho), cada um com o seu treino, limiar e aprendizado. Trocar não apaga nada; se o v6 não carregar no aparelho, o app volta para o v4. O pacote de configuração leva o treino dos dois.
- Modo desenvolvedor: "Hey Tony, modo desenvolvedor" troca o rosto (terminal verde, óculos, código caindo) e a personalidade. Perguntas e pedidos de código vão para o Claude Code da sua máquina, por uma ponte (`tools/ponte-dev/ponte.py`) que usa a sua assinatura, sem chave de API. Também conversa com Ollama/OpenAI ou Anthropic, e dita issues para o GitHub. Ver `docs/modo-desenvolvedor.md`.
- Editor da planta no app (Tela → Planta da casa): monte os cômodos numa grade de 0,5 m, arraste e estique pelos cantos, junte blocos para cômodos em L, toque numa parede para pôr porta e arraste os pontos de luz. As paredes aparecem sozinhas. Não precisa mais escrever o `planta.json`.
- Configurações num menu de 5 categorias (Conexão, Voz, Funções, Tela, Sistema) no lugar das 6 abas, com busca em todas as configurações (acha por sinônimo: “senha” leva ao token, “backup” ao pacote). Seções repetidas foram juntadas: noite e hibernar ficam lado a lado, o treino físico foi para Funções.
- "Hey Tony, boa noite": o app hiberna (microfone desligado, tela no mínimo) e acorda no horário escolhido em Engrenagem → Tela → Boa noite: hibernar, ou com um toque.
- Pacote de configuração (formato 1): importa a casa do Jarvis Home ou de um backup e exporta a sua.
- Planta de cada casa em `planta.json`, com paredes calculadas a partir dos cômodos; sem planta, só o personagem.
- Pausa total e troca com o Jarvis Home, para os dois apps conviverem no mesmo celular.
- Atualização pelo GitHub Releases, com conferência do SHA-256.
- Ferramentas (`tools/dev.sh`, checagem de privacidade, publicação), CI, ambiente pronto e guias para quem programa.

### Mudado
- Id do app `io.github.duduferaso.halocalassistant`, nome Home Control, chave de assinatura própria.
- Sem exemplos de voz de fábrica: cada casa treina a própria voz (ou importa).
- Endereço do Home Assistant começa vazio.

### Removido
- Orquestrador Python (sem uso).
