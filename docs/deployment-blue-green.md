# Blue-Green Deployment

This prototype includes Kubernetes manifests demonstrating a **blue-green**
release strategy for the stateless Spring Boot app tier. Dependencies
(Postgres, Redis, Elasticsearch, RabbitMQ) are shared across both colors;
only the application Deployment is duplicated.

## Layout

```
                    ┌─────────────────┐
                    │ Ingress / LB    │
                    └────────┬────────┘
                             │
                    ┌────────▼────────┐
                    │ Service         │
                    │ selector.color  │  ◄── patched at cutover
                    └────────┬────────┘
              ┌──────────────┴──────────────┐
              ▼                             ▼
     ┌─────────────────┐          ┌─────────────────┐
     │ doc-search-blue │          │ doc-search-green│
     │ 2 replicas      │          │ 2 replicas      │
     │ image:...:blue  │          │ image:...:green │
     └─────────────────┘          └─────────────────┘
              │                             │
              └──────────────┬──────────────┘
                             ▼
              Shared: Postgres, Redis, ES, RabbitMQ
```

| File | Purpose |
|------|---------|
| `k8s/namespace.yaml` | `doc-search` namespace |
| `k8s/configmap.yaml` | Non-secret env config |
| `k8s/secret.yaml` | DB credentials (prototype values) |
| `k8s/deployment-blue.yaml` | Blue app Deployment |
| `k8s/deployment-green.yaml` | Green app Deployment |
| `k8s/service.yaml` | ClusterIP Service; selector chooses active color |
| `k8s/switch-traffic.sh` | Patches Service to route to blue or green |

## Initial deploy

```bash
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/secret.yaml
kubectl apply -f k8s/deployment-blue.yaml
kubectl apply -f k8s/service.yaml   # routes to blue by default
```

Build and tag images (example):

```bash
docker build -t doc-search-service:blue .
docker build -t doc-search-service:green .
# push to your registry and update image names in deployments
```

## Blue-green release procedure

1. **Deploy green (idle)** — green receives no traffic while blue serves live:
   ```bash
   kubectl apply -f k8s/deployment-green.yaml
   kubectl rollout status deployment/doc-search-green -n doc-search
   ```

2. **Smoke-test green** — port-forward past the Service selector:
   ```bash
   kubectl port-forward deployment/doc-search-green 8081:8080 -n doc-search
   curl http://localhost:8081/actuator/health
   ```

3. **Switch traffic** — atomic selector patch (zero-downtime cutover):
   ```bash
   chmod +x k8s/switch-traffic.sh
   ./k8s/switch-traffic.sh green
   ```

4. **Monitor** — watch error rate and p95 latency (Prometheus/Grafana). Roll
   back instantly if needed:
   ```bash
   ./k8s/switch-traffic.sh blue
   ```

5. **Retire old color** — after soak period, scale down or delete the previous
   Deployment:
   ```bash
   kubectl delete deployment doc-search-blue -n doc-search
   ```

## Why this works for this service

- **Stateless app pods** — no session affinity; any color can serve any request.
- **Shared data plane** — both colors read/write the same Postgres, Redis, ES,
  and RabbitMQ, so schema and index compatibility must be maintained across
  releases (backward-compatible API changes only, or migrate before cutover).
- **Readiness probes** — `/actuator/health/readiness` prevents routing to pods
  still starting (already enabled in `application.yml`).

## Production extensions

- Push images to a registry (ECR/GCR/ACR) with immutable tags, not `:blue`/`:green`.
- Use Argo Rollouts or Flagger for automated canary analysis before full cutover.
- Run database migrations as a **pre-cutover Job**, not inside rolling app pods.
- Pair with Ingress weight splitting for gradual traffic shift (10% → 50% → 100%).
