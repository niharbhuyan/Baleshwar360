#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

echo "=== 1. Verifying Node.js Backend (News, Weather, Alerts & Tourism APIs) ==="
npm test --prefix backend/node-service

echo "=== 2. Running Android Unit Tests ==="
./gradlew :app:testDebugUnitTest --console=plain

echo "=== 3. Building Signed Release Android App Bundle (.aab) ==="
./gradlew :app:bundleRelease --console=plain

AAB_PATH="$ROOT_DIR/app/build/outputs/bundle/release/app-release.aab"
if [ ! -f "$AAB_PATH" ]; then
  echo "ERROR: Expected signed bundle not found at $AAB_PATH" >&2
  exit 1
fi
ls -lh "$AAB_PATH"

if [ -d "$ROOT_DIR/react-native-app/node_modules" ]; then
  echo "=== 4. Running React Native TypeScript & Bundle Verification ==="
  npm run typecheck --prefix react-native-app
  npm run bundle:check --prefix react-native-app
else
  echo "=== 4. Skipping React Native check (run 'npm install --prefix react-native-app' to enable) ==="
fi

echo "=== All checks and Play Store AAB packaging succeeded ==="
