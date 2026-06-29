#!/usr/bin/env bash
# Seeds sample documents for load testing. Requires the stack to be running.
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
TENANT="${TENANT:-tenant-bench}"
COUNT="${COUNT:-200}"

tags=("finance" "quarterly" "ops" "engineering" "legal")
titles=("Revenue report" "Engineering roadmap" "Legal review" "Ops runbook" "Quarterly forecast")

echo "Seeding ${COUNT} documents for tenant ${TENANT}..."

for i in $(seq 1 "$COUNT"); do
  tag="${tags[$((i % ${#tags[@]}))]}"
  title="${titles[$((i % ${#titles[@]}))]} #${i}"
  curl -s -o /dev/null -X POST "${BASE_URL}/documents" \
    -H "X-Tenant-Id: ${TENANT}" \
    -H "Content-Type: application/json" \
    -d "{\"title\":\"${title}\",\"content\":\"Sample document about ${tag} topics for benchmark ${i}\",\"tags\":\"${tag},bench\"}"
done

echo "Waiting for indexing pipeline..."
sleep 5
echo "Done. Run: k6 run benchmarks/k6-search.js"
