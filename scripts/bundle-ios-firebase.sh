#!/bin/sh
set -eu

config="$SRCROOT/Config/Firebase/$VVN_ENVIRONMENT.plist"
destination="$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH/GoogleService-Info.plist"

if [ ! -f "$config" ]; then
  rm -f "$destination"
  if [ "$CONFIGURATION" = "ProductionRelease" ]; then
    echo "error: Agrega iosApp/Config/Firebase/production.plist antes de generar el archive." >&2
    exit 1
  fi
  exit 0
fi

if [ "$(/usr/libexec/PlistBuddy -c 'Print :BUNDLE_ID' "$config")" != "$PRODUCT_BUNDLE_IDENTIFIER" ]; then
  echo "error: El bundle ID del plist de Firebase no corresponde al ambiente de VVN." >&2
  exit 1
fi

cp "$config" "$destination"
