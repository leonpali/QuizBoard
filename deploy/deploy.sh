#!/usr/bin/env bash
set -euo pipefail

SERVER="${1:?Usage: deploy/deploy.sh user@server}"
cd "$(dirname "$0")/.."

./gradlew build
docker build -t quizabfahrt:latest .
docker save quizabfahrt:latest | gzip | ssh "$SERVER" 'cat > /tmp/quizabfahrt.tar.gz'

echo "Restarting the app on $SERVER (this ends all running quizzes)..."
ssh -t "$SERVER" 'sudo /usr/local/bin/quizabfahrt-deploy < /tmp/quizabfahrt.tar.gz; status=$?; rm /tmp/quizabfahrt.tar.gz; exit $status'
