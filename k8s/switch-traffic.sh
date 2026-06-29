#!/usr/bin/env bash
# Switches live traffic between blue and green deployments by patching the Service selector.
set -euo pipefail

COLOR="${1:-}"
NAMESPACE="${NAMESPACE:-doc-search}"

if [[ "$COLOR" != "blue" && "$COLOR" != "green" ]]; then
  echo "Usage: $0 blue|green"
  exit 1
fi

echo "Switching doc-search Service to color=${COLOR}..."
kubectl patch service doc-search -n "$NAMESPACE" \
  --type merge \
  -p "{\"spec\":{\"selector\":{\"color\":\"${COLOR}\"}}}"

echo "Waiting for endpoints..."
kubectl rollout status deployment/doc-search-"${COLOR}" -n "$NAMESPACE" --timeout=120s

echo "Active color: ${COLOR}"
kubectl get endpoints doc-search -n "$NAMESPACE"
