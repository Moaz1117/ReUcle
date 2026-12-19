# Run from the repository root:  powershell -ExecutionPolicy Bypass -File scripts/deploy.ps1
$ErrorActionPreference = "Stop"
$services = @("user-service","bin-service","collection-service","fleet-service","material-service","inventory-service","reward-service","payment-service","shop-service","marketplace-service","analytics-service","notification-service")
minikube start --cpus=4 --memory=4096
if ($LASTEXITCODE) { throw "minikube start failed (is Docker Desktop running?)" }
foreach ($s in $services) {
  docker build --build-arg SERVICE=$s -t reucle/${s}:v1 .
  if ($LASTEXITCODE) { throw "build failed: $s" }
  minikube image load reucle/${s}:v1
}
kubectl apply -f k8s/
kubectl -n reucle wait --for=condition=available deployment --all --timeout=300s
kubectl -n reucle get pods
