#!/bin/sh
set -eu
python3 - <<'PY'
import os,urllib.parse
mode=os.environ.get('VVN_ENVIRONMENT','')
url=urllib.parse.urlsplit(os.environ.get('VVN_API_BASE_URL',''))
local=mode=='staging' and os.environ.get('CONFIGURATION','').endswith('Debug') and url.hostname in ('localhost','127.0.0.1','::1')
assert mode in ('staging','production'), 'Falta configurar el ambiente de VVN'
assert url.hostname and not url.username and not url.password and not url.query and not url.fragment and url.path.rstrip('/')=='/api/v1', 'Configura VVN_API_BASE_URL con la URL real terminada en /api/v1'
assert url.scheme=='https' or (local and url.scheme=='http'), 'HTTPS obligatorio; HTTP local solo en staging debug'
PY
