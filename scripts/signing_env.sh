# Sourced by build.yml: turns the repo secrets into the variables app/build.gradle reads.
# Either SIGNING_KEY ("<password>.<keystore as base64>", one value made on a phone),
# or KEYSTORE_BASE64 + KEYSTORE_PASSWORD + KEY_ALIAS + KEY_PASSWORD.
: "${RUNNER_TEMP:?}"
if [ -n "${SIGNING_KEY:-}" ] && [ -n "${KEYSTORE_BASE64:-}" ]; then
  # two keys: guessing wrong would break updates for everyone who has the app
  echo "::error::SIGNING_KEY and KEYSTORE_BASE64 are both set. Keep only the one already used for releases."
  exit 1
fi
if [ -n "${SIGNING_KEY:-}" ]; then
  SIGNING_KEY=$(printf '%s' "$SIGNING_KEY" | tr -d '[:space:]')
  KEYSTORE_PASSWORD=${SIGNING_KEY%%.*}
  KEYSTORE_BASE64=${SIGNING_KEY#*.}
  KEY_PASSWORD=$KEYSTORE_PASSWORD
  KEY_ALIAS=tftscryer
  # GitHub hides the whole secret in logs, not this part of it
  echo "::add-mask::$KEYSTORE_PASSWORD"
fi
KEYSTORE_FILE=$RUNNER_TEMP/tftscryer.keystore
trap 'rm -f "$KEYSTORE_FILE"' EXIT
export KEYSTORE_FILE KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD
if ! (umask 077; printf '%s' "$KEYSTORE_BASE64" | base64 -d > "$KEYSTORE_FILE") 2>/dev/null ||
   ! keytool -list -keystore "$KEYSTORE_FILE" -alias "$KEY_ALIAS" -storepass:env KEYSTORE_PASSWORD > /dev/null; then
  echo "::error::The registered signing key is cut off or its password does not match. Register it again from your backup."
  exit 1
fi
unset SIGNING_KEY KEYSTORE_BASE64
