#!/bin/sh
set -eu
python3 - <<'PY'
import ipaddress,os,urllib.parse
mode=os.environ.get('VVN_ENVIRONMENT','')
url=urllib.parse.urlsplit(os.environ.get('VVN_API_BASE_URL',''))
host=url.hostname or ''
private_ipv4=False
try:
    address=ipaddress.IPv4Address(host)
    private_ipv4=any(address in ipaddress.IPv4Network(block) for block in ('10.0.0.0/8','172.16.0.0/12','192.168.0.0/16'))
except ipaddress.AddressValueError:
    pass
local=mode=='staging' and os.environ.get('CONFIGURATION','')=='StagingDebug' and (host in ('localhost','127.0.0.1','::1') or private_ipv4)
assert mode in ('staging','production'), 'Falta configurar el ambiente de VVN'
assert url.hostname and not url.username and not url.password and not url.query and not url.fragment and url.path.rstrip('/')=='/api/v1', 'Configura VVN_API_BASE_URL con la URL real terminada en /api/v1'
assert url.scheme=='https' or (local and url.scheme=='http'), 'HTTPS obligatorio; HTTP local solo en staging debug'
PY
