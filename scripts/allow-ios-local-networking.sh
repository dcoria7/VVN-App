#!/bin/sh
set -eu

# Solo StagingDebug puede usar la API por HTTP en localhost o una IP privada (ver
# validate-ios-environment.sh). Desde iOS 17, ATS bloquea las conexiones a direcciones
# IP salvo que la app declare NSAllowsLocalNetworking. La excepción se agrega únicamente
# al Info.plist de esa configuración, así que los builds de producción no la llevan.
[ "$CONFIGURATION" = "StagingDebug" ] || exit 0

plist="$TARGET_BUILD_DIR/$INFOPLIST_PATH"
buddy=/usr/libexec/PlistBuddy

"$buddy" -c "Print :NSAppTransportSecurity" "$plist" >/dev/null 2>&1 \
  || "$buddy" -c "Add :NSAppTransportSecurity dict" "$plist"
"$buddy" -c "Delete :NSAppTransportSecurity:NSAllowsLocalNetworking" "$plist" >/dev/null 2>&1 || true
"$buddy" -c "Add :NSAppTransportSecurity:NSAllowsLocalNetworking bool true" "$plist"
