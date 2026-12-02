#!/usr/bin/env bash
# Nightly cron, e.g.: 0 3 * * * /opt/any-book/deploy/backup.sh >> /var/log/any-book-backup.log 2>&1
set -euo pipefail
cd "$(dirname "$0")/.."
BACKUP_DIR="${BACKUP_DIR:-./backups}"
KEEP_DAYS="${KEEP_DAYS:-7}"
mkdir -p "$BACKUP_DIR"
OUT="$BACKUP_DIR/anybook-$(date +%F).sql.gz"
docker compose exec -T db pg_dump -U anybook anybook | gzip > "$OUT.tmp"
mv "$OUT.tmp" "$OUT"
find "$BACKUP_DIR" -name 'anybook-*.sql.gz' -mtime +"$KEEP_DAYS" -delete
echo "Backup written: $OUT"
