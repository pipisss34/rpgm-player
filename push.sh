#!/usr/bin/env bash
# Termux (gh sudah login): bash push.sh [nama-repo]
# Membuat repo PUBLIC (kalau belum ada), commit, push.
set -euo pipefail
REPO="${1:-rpgm-player}"

[ -d .git ] || git init -b main
git config user.name  >/dev/null 2>&1 || git config user.name  "$(gh api user -q .login)"
git config user.email >/dev/null 2>&1 || git config user.email "$(gh api user -q '.id')+$(gh api user -q .login)@users.noreply.github.com"

git add -A
git commit -m "RPGM Player" >/dev/null 2>&1 || echo "(tidak ada perubahan baru untuk di-commit)"

if git remote get-url origin >/dev/null 2>&1; then
  git push -u origin HEAD
else
  gh repo create "$REPO" --public --source=. --remote=origin --push
fi
echo "Repo: $(gh repo view --json url -q .url)"
echo "Pantau build: gh run watch   |   Rilis: $(gh repo view --json url -q .url)/releases"
