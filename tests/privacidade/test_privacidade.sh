#!/usr/bin/env bash
# A checagem de privacidade também olha arquivos novos, ainda não rastreados pelo Git.
# (A ponte do modo desenvolvedor passou pela checagem local com um IP 10.x e só o CI pegou.)
set -u
RAIZ="$(cd "$(dirname "$0")/../.." && pwd)"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
falhas=0
ok() { if [ "$1" = 0 ]; then echo "PASSOU $2"; else echo "FALHOU $2"; falhas=$((falhas + 1)); fi; }
cd "$T" && git init -q && mkdir tools && cp "$RAIZ/tools/checar_privacidade.sh" tools/
echo "limpo" > ok.txt && git add ok.txt tools && git -c user.name=t -c user.email=t@t commit -qm x
tools/checar_privacidade.sh >/dev/null 2>&1; ok $? "repositório limpo passa"
# os endereços são montados em partes para este arquivo não conter um IP da rede por extenso
A=10; B=192; C=168
echo "ip = \"$A.20.30.40\"" > novo.py
tools/checar_privacidade.sh >/dev/null 2>&1; r=$?; [ $r -ne 0 ]; ok $? "arquivo novo não rastreado com IP da rede é barrado"
rm novo.py; echo "ip = \"$B.$C.1.9\"" > preparado.py && git add preparado.py
tools/checar_privacidade.sh >/dev/null 2>&1; r=$?; [ $r -ne 0 ]; ok $? "arquivo preparado com IP da rede é barrado"
git rm -q --cached preparado.py && rm preparado.py; echo 'doc = "192.0.2.1"' > doc.py
tools/checar_privacidade.sh >/dev/null 2>&1; ok $? "endereço de documentação (192.0.2.x) passa"
[ $falhas = 0 ] && echo "TODOS OS TESTES PASSARAM" || echo "$falhas FALHARAM"
