#!/usr/bin/env bash
# Agenda por voz, luzes, clima, alertas e avisos contra o HA simulado (código real do app, na JVM).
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
   $A/calendar/*.kt $A/home/HomeApi.kt $A/home/HomeParser.kt $A/home/FloorPlan.kt $A/home/Planta.kt $A/home/Forecast.kt jvm/OrgJson.kt jvm/JLogStub.kt jvm_casa/CasaTest.kt $T/
"$KOTLINC" $T/*.kt -d $T/test.jar 2>&1 | grep error || true
python3 mock_ha.py > $T/mock.log 2>&1 & M=$!
trap 'kill $M 2>/dev/null; rm -rf $T' EXIT
# espera o HA falso aceitar conexão (um tempo fixo às vezes não bastava)
for i in $(seq 1 50); do python3 -c "import socket;socket.create_connection(('127.0.0.1',18123),0.2).close()" 2>/dev/null && break; sleep 0.2; done
java -Duser.timezone=America/Sao_Paulo -Dstdout.encoding=UTF-8 -cp "$T/test.jar:$KHOME/lib/kotlin-stdlib.jar" CasaTestKt
