#!/usr/bin/env bash
# Roda o cliente direto do app (MiniWebSocket + HaDirectBackend, código real) na JVM contra o HA falso.
# Requer: kotlinc (KOTLINC=...), java, python3 com aiohttp.
set -e
cd "$(dirname "$0")"
KOTLINC="${KOTLINC:-kotlinc}"
KHOME="$(cd "$(dirname "$(readlink -f "$(command -v "$KOTLINC")")")/.." && pwd)"
A=../android/app/src/main/java/io/github/duduferaso/halocalassistant
T=$(mktemp -d)
sed '/^object Backends/,$d; /import io.github.duduferaso.halocalassistant.settings.Prefs/d; /import io.github.duduferaso.halocalassistant.wakeword/d' $A/network/Backend.kt > $T/Backend.kt
# rede: a pasta inteira (lista fixa já deixou arquivo novo de fora; ver docs/LICOES.md), menos o que depende do Android
for f in $A/network/*.kt; do case "$(basename "$f")" in Backend.kt|JarvisApi.kt) ;; *) cp "$f" $T/ ;; esac; done
cp $A/commands/*.kt $A/calendar/CalendarParser.kt $A/calendar/CalendarAssistant.kt $A/calendar/CalendarModel.kt $A/domain/AssistantState.kt \
   $A/calendar/*.kt $A/home/HomeApi.kt $A/home/HomeParser.kt $A/home/FloorPlan.kt $A/home/Planta.kt $A/home/Forecast.kt jvm/*.kt $T/
"$KOTLINC" $T/*.kt -d $T/test.jar 2>&1 | grep error || true
python3 mock_ha.py & M=$!
# ponte do modo desenvolvedor com um "claude" falso (a de verdade, tools/ponte-dev/ponte.py)
echo "chave-de-teste-ponte-123456" > $T/chave
echo "" > $T/texto.txt   # o "Whisper" falso da ponte devolve o que estiver aqui (perfil IA)
python3 ../tools/ponte-dev/ponte.py --pasta ponte --porta 18787 --endereco 127.0.0.1 --claude "$PWD/ponte/claude_falso.py" \
  --espera-max 1 --texto-falso $T/texto.txt --chave-arquivo $T/chave > $T/ponte.log 2>&1 & P=$!
trap 'kill $M $P 2>/dev/null; rm -rf $T' EXIT
# espera o HA falso (18123) e a ponte (18787) aceitarem conexão (um tempo fixo às vezes não bastava)
for i in $(seq 1 50); do
  python3 -c "import socket,sys;[socket.create_connection(('127.0.0.1',p),0.2).close() for p in (18123,18787)]" 2>/dev/null && break
  sleep 0.2
done
PONTE_URL=http://127.0.0.1:18787 PONTE_CHAVE=chave-de-teste-ponte-123456 PONTE_TEXTO=$T/texto.txt java -Dstdout.encoding=UTF-8 -cp "$T/test.jar:$KHOME/lib/kotlin-stdlib.jar" MainKt
