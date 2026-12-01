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
cp $A/network/HaDirectBackend.kt $A/network/AiClient.kt $A/network/MiniWebSocket.kt $A/network/TextCorrector.kt $A/network/CommandMatcher.kt $A/commands/*.kt $A/calendar/CalendarParser.kt $A/calendar/CalendarAssistant.kt $A/calendar/CalendarModel.kt $A/domain/AssistantState.kt \
   $A/calendar/*.kt $A/home/HomeApi.kt $A/home/HomeParser.kt $A/home/FloorPlan.kt $A/home/Planta.kt $A/home/Forecast.kt jvm/*.kt $T/
"$KOTLINC" $T/*.kt -d $T/test.jar 2>&1 | grep error || true
python3 mock_ha.py & M=$!
# ponte do modo desenvolvedor com um "claude" falso (a de verdade, tools/ponte-dev/ponte.py)
echo "chave-de-teste-ponte-123456" > $T/chave
python3 ../tools/ponte-dev/ponte.py --pasta ponte --porta 18787 --endereco 127.0.0.1 --claude "$PWD/ponte/claude_falso.py" \
  --espera-max 1 --chave-arquivo $T/chave > $T/ponte.log 2>&1 & P=$!
trap 'kill $M $P 2>/dev/null; rm -rf $T' EXIT
sleep 1.5
PONTE_URL=http://127.0.0.1:18787 PONTE_CHAVE=chave-de-teste-ponte-123456 java -Dstdout.encoding=UTF-8 -cp "$T/test.jar:$KHOME/lib/kotlin-stdlib.jar" MainKt
