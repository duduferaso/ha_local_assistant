# Manual do Home Control

Como instalar, configurar e usar o Home Control: cada tela, cada configuração e cada coisa que dá para pedir por voz.

> Vale para a versão **2.0.0-alfa.9** em diante. Para programar no projeto, o guia é o [`AGENTS.md`](../AGENTS.md).

**Sumário**

1. [Primeiros passos](#1-primeiros-passos)
2. [A tela](#2-a-tela)
3. [Falando com o Tony](#3-falando-com-o-tony)
4. [O que dá para pedir](#4-o-que-dá-para-pedir)
5. [Perfis e modo desenvolvedor](#5-perfis-e-modo-desenvolvedor)
6. [Todas as configurações](#6-todas-as-configurações)
7. [Problemas comuns](#7-problemas-comuns)

---

## 1. Primeiros passos

### 1.1 Instalar

1. No celular (Android 8.0 ou mais novo, 64 bits), abra a [última versão](https://github.com/duduferaso/ha_local_assistant/releases/latest) e baixe o arquivo `HomeControl-….apk`.
2. Abra o arquivo baixado. Na primeira vez, o Android pede para permitir a instalação desta origem.
3. Abra o Home Control e permita o **microfone** e as **notificações**.

As próximas versões chegam pelo próprio app (veja [Atualizações](#atualizações)).

### 1.2 Escolher o perfil

Toque na **engrenagem** (canto de baixo, à direita) → **Conexão** → **Perfil de uso**:

| Perfil | Para quem | Precisa de |
|---|---|---|
| **Casa** | assistente de parede da casa | Home Assistant |
| **IA para programar** | assistente de mesa para conversar com o Claude Code | só a ponte no computador (sem Home Assistant) |
| **Casa + IA** (padrão) | os dois no mesmo celular, trocando por voz | Home Assistant e, para a IA, a ponte |

Dá para ter um celular de cada: um na parede como **Casa**, outro na mesa como **IA**. O perfil IA está explicado em [Perfis e modo desenvolvedor](#5-perfis-e-modo-desenvolvedor).

### 1.3 Conectar ao Home Assistant (perfis Casa e Casa + IA)

1. No Home Assistant, crie um **usuário só para o app, sem administrador**. Entre com ele e gere um **token de longa duração** (Perfil → Segurança).
2. No app: **Conexão → Home Assistant**. Preencha o **Endereço** (por exemplo, `homeassistant.local:8123`) e cole o **Token**.
3. Toque em **Testar conexão**.

O Home Assistant precisa de um assistente de voz com transcrição (por exemplo, faster-whisper), voz (por exemplo, Piper) e o agente de conversa. As integrações abaixo são opcionais, cada uma liga uma função:

| Integração no HA | Liga no app |
|---|---|
| Met.no (ou outra de clima) | clima na tela e previsão por voz |
| Lista de compras / Tarefas locais | listas por voz |
| Calendário local ou Google Calendar | agenda por voz e na tela |
| Auxiliar de texto `input_text.jarvis_aviso` | avisos falados vindos de automações |

### 1.4 Treinar a sua voz

O Home Control não vem com a chamada pronta: ele aprende o **"Hey Tony"** com a voz de quem mora na casa. Isso faz funcionar com qualquer sotaque, de longe e com a TV ligada.

1. **Voz → Treinar a minha voz** (cada pessoa da casa faz o seu).
2. Diga **"Hey Tony"** 6 vezes, logo depois de cada bipe.
3. Depois, **fale normalmente sem dizer "Hey Tony"** por 15 segundos. Converse, leia algo em voz alta ou deixe a TV ligada. É assim que ele aprende o que **não** é a chamada.
4. Ele mostra quantas das suas chamadas reconheceu. Toque em **Salvar e usar**.

Para treinar bem:
- Treine **de onde você costuma chamar**, com o barulho normal da casa.
- Faça o treino de cada pessoa.
- **"Começar (somar à voz atual)"** junta os exemplos novos aos que já existem; **"Começar do zero"** apaga os antigos.

Quem vem do Jarvis Home pode trazer tudo pronto em **Sistema → Pacote de configuração → Importar pacote**.

### 1.5 Deixar o celular na parede

Em **Tela → Aparelho**:
- ligue **Modo terminal**: aperte o botão Home e escolha o Home Control como padrão; ele volta sozinho depois de reiniciar;
- ligue **Manter tela ligada** e **Iniciar com o aparelho**.

Em **Sistema → Diagnóstico**, toque em **Desativar otimização de bateria**. Em celulares Xiaomi, siga também a nota que aparece ali (início automático).

---

## 2. A tela

### O rosto

| Gesto | O que faz |
|---|---|
| **Toque** no rosto | começa a ouvir um comando (como se você tivesse dito "Hey Tony"); se ele estiver falando, interrompe |
| **Toque e segure** no rosto | liga ou desliga o assistente (desligado, o microfone fica fechado). Também acorda da hibernação e sai da pausa total |

A expressão mostra o estado: atento ouvindo, pensando, falando, dormindo. No **modo desenvolvedor**, o rosto fica verde de terminal, com óculos, código caindo ao fundo e `>_ dev`.

### O resto da tela

| Elemento | Toque |
|---|---|
| **Planta da casa** (em espera, se montada) | toque num cômodo liga ou desliga a luz dele; toque e segure escolhe quais luzes e relés do HA o cômodo controla |
| **Luzes** | liga e desliga |
| **Clima** | mostra a previsão da semana |
| **Próximos compromissos** | abre a agenda |
| **Timer tocando** | para o alarme (dizer "Hey Tony" também para) |
| **Aviso na tela** | some com um toque |
| **Engrenagem** | configurações |

À noite, com o modo noite ligado, o primeiro toque só acende a tela.

---

## 3. Falando com o Tony

Dá para chamar de dois jeitos:

- **Tudo de uma vez:** "Hey Tony, liga a luz da sala."
- **Com pausa:** "Hey Tony"… *bipe*… "liga a luz da sala."

Depois do bipe, ele ouve até você parar de falar; o tempo de silêncio que encerra o comando se ajusta em **Voz → Escuta e resposta**. Quando a resposta é uma pergunta, o microfone reabre sozinho para você responder sem chamar de novo.

Errou? Diga **"Hey Tony, não era isso"** (ou "errou", "desfaz"). Ele desfaz o último aprendizado.

O que o app não resolve sozinho vai para o agente de conversa do Home Assistant (ou para a IA, no modo desenvolvedor).

---

## 4. O que dá para pedir

Cada função pode ser ligada ou desligada nas configurações.

### Luzes
- "liga a luz da sala", "apaga a luz do quarto", "acende a luz da cozinha"
- só o nome, como um interruptor: "luz da cozinha" (se estava acesa, apaga)
- perguntas, porcentagem e cores ("deixa a sala em 50%") vão para o Home Assistant

O app tolera erros do Whisper ("deliga", "luz do quatro"). Para quem fala de um jeito que ele erra sempre, use **Treinar comandos de luz** em **Funções → Luzes**.

### Timers e alarmes
- "timer de 10 minutos", "me avisa em meia hora", "alarme às 7h", "me acorda às 6 e meia"
- "quanto falta?", "cancela o timer", "para"

Timers e alarmes falam sempre, mesmo no modo noite.

### Listas
- "coloca leite e pão na lista de compras", "o que tem na lista?", "comprei leite"
- "coloca pagar a conta de luz na lista de tarefas"

### Agenda
- "marca dentista amanhã às 15h", "me lembra de tirar o lixo amanhã de manhã"
- "o que eu tenho amanhã?", "desmarca o último compromisso"

### Previsão do tempo
- "vai chover amanhã?", "como vai estar o tempo no sábado?", "previsão da semana", "vai fazer frio?"

### Treino físico
- "treino de 5 exercícios e 5 séries", "treino de 30 minutos"
- "pausa", "continua", "quanto falta?", "para o treino"

Ele anuncia a série e o exercício em voz alta, e a tela mostra a fase e a contagem. Tempos e quantidades padrão se ajustam em **Funções → Treino físico**.

### Boa noite
- **"Hey Tony, boa noite"** (só a despedida, sem outro pedido): ele responde e **hiberna**. O microfone desliga e a tela vai ao mínimo. Ele acorda no horário escolhido em **Tela → Boa noite: hibernar**, ou antes com toque e segure no rosto.

### Avisos do Home Assistant
Uma automação escreve uma frase em `input_text.jarvis_aviso` e o Home Control mostra e fala o aviso ("a máquina de lavar terminou"). Veja **Funções → Avisos do Home Assistant**.

### Modo desenvolvedor
- para entrar: "modo desenvolvedor", "ativar modo dev", "habilita o modo dev"; para sair: "sai do modo desenvolvedor", "cancelar modo dev", "desativa o modo dev" (perfil Casa + IA)
- perguntas e pedidos de código: "por que o detector não me ouviu?", "roda os testes"
- "anota uma issue: o alarme não para quando eu chamo"

Detalhes na próxima seção.

---

## 5. Perfis e modo desenvolvedor

No **modo desenvolvedor**, o Tony vira um colega programador. Ele conversa com o **Claude Code do seu computador**: enxerga o projeto e responde por voz, em frases curtas. Não precisa de chave de API: usa a sua assinatura do Claude.

### Passo a passo

1. **No computador**, dentro da pasta do projeto, rode a ponte (só precisa de Python 3.8+):
   ```bash
   python3 tools/ponte-dev/ponte.py --pasta .
   ```
   Ela mostra o **endereço** (`ip:8787`) e a **chave de pareamento**. Para o perfil IA (sem Home Assistant), instale também o Whisper uma vez: `pip install faster-whisper`.
2. **No celular:** **Sistema → Modo desenvolvedor → Conectar a: Claude Code na sua máquina**. Preencha o endereço e a chave e toque em **Testar a conexão**.
3. **Ligue o modo:**
   - no perfil **Casa + IA**: diga "Hey Tony, modo desenvolvedor";
   - no perfil **IA**: o modo já fica sempre ligado.

### O que muda em cada perfil

| | Casa | IA | Casa + IA |
|---|---|---|---|
| Home Assistant | sim | **não** | sim |
| Modo desenvolvedor | desligado | sempre | por voz |
| Quem transcreve | Whisper do HA | **Whisper no computador** (ponte) | Whisper do HA |
| Voz das respostas | Piper do HA | voz do Android | Piper do HA |
| Comandos da casa | todos | timers e "boa noite" | todos |

### Permissões e segurança
- **Permissões:** o Claude Code só **lê** o projeto, a menos que você inicie a ponte com `--nivel edicao` (aí ele também edita arquivos). Essa permissão só se muda no computador. `commit` e `push` nunca são feitos.
- **Tarefas longas:** ele diz "Deixa comigo" e fala o resultado quando terminar.
- **Issues ditadas:** ficam em **Sistema → Modo desenvolvedor → Issues ditadas**, para abrir no GitHub já preenchidas (revise antes de enviar), compartilhar ou apagar.
- **Rede:** não abra a porta da ponte para a internet. Cada pessoa usa a própria ponte com o próprio login.

Também dá para conectar a **Ollama** (de graça, na rede de casa) ou a uma chave de **OpenAI/Anthropic** (cobrada à parte), mas nesses casos a IA só conversa: não enxerga o projeto.

Tudo sobre a ponte (iniciar com o computador, custos, termos de uso): [`modo-desenvolvedor.md`](modo-desenvolvedor.md).

---

## 6. Todas as configurações

A engrenagem abre um menu com 5 categorias. **A busca no topo** procura em tudo, inclusive por sinônimos: "senha" acha o token, "backup" acha o pacote, "sensibilidade" acha a exigência da chamada. As alterações valem ao tocar em **Salvar**.

### Conexão

#### Perfil de uso
| Opção | O que faz |
|---|---|
| **Este celular é…** | Casa, IA para programar ou Casa + IA (veja [1.2](#12-escolher-o-perfil)) |

#### Home Assistant
| Opção | O que faz |
|---|---|
| **Endereço** | onde está o seu Home Assistant (ex.: `homeassistant.local:8123`) |
| **Token** | token de longa duração do usuário do app. Fica cifrado no celular; deixe vazio para manter o atual |
| **Pipeline (opcional)** | qual assistente de voz do HA usar. Vazio = o preferido do HA |
| **Testar conexão** | confere se o endereço responde e se o token é aceito |

#### Avançado
| Opção | O que faz |
|---|---|
| **Conectar direto ao Home Assistant** | deixe ligado. Desligue só se usar o orquestrador antigo (porta 8765) |
| **Terminal** | nome do aparelho no orquestrador antigo |

### Voz

#### Chamada: "Hey Tony"
| Opção | O que faz | Quando mexer |
|---|---|---|
| **Assistente ativo** | desligado = microfone fechado. Para ligar de novo, toque e segure no rosto | quando quiser silêncio total |
| **Ativar por voz** | desligado = não escuta o "Hey Tony"; o microfone só abre quando você toca no rosto | se preferir só o toque |
| **Detector de fala** | **Silero v4** (o de sempre, bom com fala baixa e distante) ou **v6** (melhor com barulho, menos risco de ativar sozinho). Cada um tem o seu treino: trocar não apaga nada | se a TV, o exaustor ou a conversa atrapalham, teste o v6 (treine nele) |
| **Treinar a minha voz** | grava os exemplos da chamada (veja [1.4](#14-treinar-a-sua-voz)) | cada pessoa da casa; de novo se mudar o celular de lugar |
| **Exigência do detector pessoal** | de 0,14 a 0,25. **Maior = aciona com mais facilidade** | não atende a primeira chamada: suba 0,01 por vez. Ativa sozinho: desça |
| **Apagar os exemplos de voz** | apaga o treino do detector atual | para recomeçar do zero |

Em **Sistema → Diagnóstico**, "Última fala" mostra a distância de cada fala: a chamada aciona quando ela fica abaixo da exigência.

#### Aprendizado
| Opção | O que faz |
|---|---|
| **Aprender quando um comando dá certo** | quando um comando é executado de verdade, aquele "Hey Tony" (com o barulho real da casa) vira mais um exemplo, até 10. Frases que só deram certo depois de corrigidas passam a ir direto. Conversa nunca vira exemplo |
| **Ver o que aprendeu** | mostra as chamadas e as correções aprendidas |
| **Esquecer o aprendizado** | apaga o aprendido; o treino feito por vocês continua |

#### Escuta e resposta
| Opção | O que faz |
|---|---|
| **Silêncio para encerrar o comando** | quanto tempo calado ele espera para entender que você terminou (padrão 900 ms). Corta você no meio? Aumente. Demora a responder? Diminua |
| **Volume da resposta** | volume da voz e do bipe |
| **Bipe ao começar a ouvir** | o bipe depois do "Hey Tony" |

### Funções

| Seção | Opções |
|---|---|
| **Luzes** | **Ligar e desligar luzes pelo próprio app**: o app aciona a luz direto, sem depender das frases do HA. **Treinar comandos de luz**: cada pessoa grava os comandos do seu jeito, e o app aprende como o Whisper escreve a voz dela |
| **Entender melhor os comandos** | **Corrigir nomes da casa**: compara o que o Whisper ouviu com os nomes dos cômodos e dispositivos do HA ("luz do zoquart" → "luz do quarto"). **Palavras e frases extras**: nomes de scripts e comandos personalizados, escritos do jeito que você fala. Scripts e automações do HA com nome começando por `Voz:`, `Comando:` ou `Jarvis:` (ex.: "Voz: modo cinema") também entram sozinhos |
| **Listas de compras e de tarefas** | **Listas por voz** e a escolha de qual lista do HA é a de compras e qual é a de tarefas |
| **Agenda** | **Marcar e consultar a agenda por voz**, a agenda que recebe os compromissos novos, **Abrir a agenda**, **Testar agenda**, **Falar os lembretes na hora** e **Avisar antes do compromisso** (de 0 a 60 min) |
| **Avisos do Home Assistant** | mostra se o auxiliar `input_text.jarvis_aviso` existe e como criar. **Testar aviso** manda uma frase de teste |
| **Treino físico** | **Ajustar o padrão do treino**: tempos de exercício, descanso, quantidades |

### Tela

| Seção | Opções |
|---|---|
| **Tela inicial** | mostrar relógio, luzes (tocar liga e desliga), clima e próximos compromissos |
| **Planta da casa** | **Montar / Editar a planta**: veja o editor abaixo. **Mostrar a planta 3D** (em espera). **Apagar a planta** (a voz e as luzes continuam) |
| **Alerta do servidor** | temperatura de alerta do servidor (50–95 °C) e quais sensores usar (vazio = detecta sozinho). Também alerta com disco acima de 90% |
| **Noite** | **Tela no mínimo à noite** (o primeiro toque só acende), horários de começo e fim, **Falar avisos e lembretes durante a noite** (desligado: só aparecem na tela), **Responder com voz baixa** e **Volume à noite**. O toque de timer e alarme continua no volume normal |
| **Boa noite: hibernar** | **"Hey Tony, boa noite" faz o app hibernar**, **Acordar sozinho** e o horário (hora e minutos) |
| **Aparelho** | **Manter tela ligada**, **Brilho sempre no mínimo** (a qualquer hora; para só à noite, use Noite), **Reduzir animações**, **Iniciar com o aparelho**, **Modo terminal** (o Home Control como tela inicial) |

#### Editor da planta
Monte a casa sem escrever arquivo nenhum. O editor tem três modos:

| Modo | Como usar |
|---|---|
| **Cômodos** | **+ Cômodo** (escolha o tipo e o nome). Arraste para mover; puxe as bolinhas dos cantos para mudar o tamanho (grade de 0,5 m). **Estender (L)** junta um bloco para cômodos em L. **Sem parede com…** tira a parede entre cômodos integrados (sala e cozinha). **Editar** troca nome e tipo; **Apagar** remove |
| **Portas** | toque numa parede para abrir uma porta; toque na porta para fechar |
| **Luzes** | arraste os pontos amarelos para onde ficam as luzes |

As paredes aparecem sozinhas. Dois dedos dão zoom e movem a vista; **Desfazer** volta o último passo; **Ver tudo** enquadra a casa. Depois de salvar, escolha as luzes de cada cômodo tocando e segurando nele, na tela inicial.

### Sistema

| Seção | Opções |
|---|---|
| <a id="atualizações"></a>**Atualizações** | **Procurar atualização**, **Avisar quando sair versão nova** (confere a cada 12 h), repositório e chave do GitHub (só se o repositório for privado). Configurações, token e treino continuam depois de atualizar |
| **Pacote de configuração** | **Exportar pacote**: um arquivo com a casa inteira (voz de cada pessoa nos dois detectores, funções, planta, comandos treinados, ajustes), com ou sem o token. **Importar pacote**: traz de um backup, de outro celular ou do Jarvis Home |
| **Modo desenvolvedor** | a chave do modo (vale no perfil Casa + IA), **Conectar a** (Claude Code na sua máquina, OpenAI/Ollama ou Anthropic), endereço, modelo, chave, **Testar a conexão** e **Issues ditadas** |
| **Diagnóstico** | estado e nível do microfone em tempo real, última ativação e distância, **Simular ativação**, **Testar alto-falante**, **Desativar otimização de bateria**, **Ver logs técnicos**, **Últimos comandos** (o que ele ouviu e o que fez) e a última vez que o app fechou sozinho |
| **Jarvis Home (app antigo)** | só aparece se o Jarvis Home estiver instalado: troca entre os dois, um ativo por vez |

---

## 7. Problemas comuns

| Problema | O que fazer |
|---|---|
| **Não atende a primeira chamada** | Suba a **exigência** 0,01 por vez. Refaça o treino de onde você chama. Com TV ou exaustor, teste o **Silero v6** (treinando nele) |
| **Ativa sozinho** (TV, conversa) | Desça a exigência. Refaça o treino falando ou com a TV ligada na parte "sem dizer Hey Tony". Teste o v6. Se aprendeu errado, "Hey Tony, não era isso" ou **Esquecer o aprendizado** |
| **Entende errado o comando** | Veja **Sistema → Diagnóstico → Últimos comandos**. Ligue **Corrigir nomes da casa**, use **Treinar comandos de luz**, ponha nomes em **Palavras extras**. No Home Assistant, um modelo maior do Whisper (`base` ou `small`) é o que mais ajuda |
| **Para de ouvir com a tela apagada** | Desative a otimização de bateria (**Diagnóstico**) e, em Xiaomi, o início automático. Use o **Modo terminal** |
| **"Microfone mudo: abra a tela do Home Control"** | O Android bloqueou o microfone em segundo plano. Abra o app; com o modo terminal, isso não volta |
| **"Não tem nenhuma entidade de clima"** | Adicione a integração **Met.no** no Home Assistant |
| **Listas ou agenda não funcionam** | Adicione **Lista de compras/Tarefas locais** ou **Calendário local** no HA, e confira a seção da função (a agenda tem **Testar agenda**) |
| **Ícone de microfone aceso com o assistente desligado** | Corrigido na alfa.9: atualize. Desligado, só toque e segure liga |
| **Modo desenvolvedor: "não consegui falar com a sua máquina"** | A ponte está rodando? O celular e o computador estão na mesma rede? Confira a chave em **Testar a conexão** |
| **Perfil IA: "a ponte não tem transcrição"** | No computador: `pip install faster-whisper` e reinicie a ponte |

Achou um bug ou tem uma ideia? Abra uma issue no [GitHub](https://github.com/duduferaso/ha_local_assistant/issues). No modo desenvolvedor, dá para ditar: "Hey Tony, anota uma issue: …".
