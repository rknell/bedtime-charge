#!/usr/bin/env bash
set -euo pipefail
repo=rknell/bedtime-charge
dir="${1:-$HOME/.local/share/bedtime-charge}"
test -s "$dir/release-password" && test -s "$dir/release.p12" || exit 1
keytool -exportcert -keystore "$dir/release.p12" -storepass:file "$dir/release-password" -alias bedtime-charge | sha256sum | grep -q '^465e720420f88a54f2e39acbd0e4d181456c1e8a45e46e580c9c6bdde1807e7f'
base64 < "$dir/release.p12" | tr -d '\n' | gh secret set BEDTIME_KEYSTORE_BASE64 --repo "$repo"
gh secret set BEDTIME_STORE_PASSWORD --repo "$repo" < "$dir/release-password"
