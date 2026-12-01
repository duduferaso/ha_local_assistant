#!/usr/bin/env python3
"""Imita o `claude -p ... --output-format json` para testar a ponte sem o Claude Code de verdade."""
import json
import os
import sys
import time

a = sys.argv[1:]
if a[:1] == ["--version"]:
    print("9.9.9 (Claude Code)")
    sys.exit(0)

texto = a[a.index("-p") + 1]
modo = a[a.index("--permission-mode") + 1] if "--permission-mode" in a else "?"
sessao = a[a.index("--resume") + 1] if "--resume" in a else None
pers = a[a.index("--append-system-prompt") + 1] if "--append-system-prompt" in a else ""
chave = "sim" if os.environ.get("ANTHROPIC_API_KEY") else "nao"

if "demora" in texto:
    time.sleep(2.5)
if "quebra" in texto:
    print(json.dumps({"type": "result", "is_error": True, "result": "Not logged in · Please run /login"}))
    sys.exit(1)
resp = f"Resposta para: {texto} | modo={modo} | sessao={sessao or 'nova'} | chave_api={chave} | pasta={os.path.basename(os.getcwd())} | pers={len(pers)}"
print(json.dumps({"type": "result", "subtype": "success", "is_error": False, "result": resp,
                  "session_id": sessao or "sessao-abc-123", "total_cost_usd": 0.01}))
