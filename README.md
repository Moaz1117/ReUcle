# ReUcle: Smart Waste Management and Recycling Platform

ReUcle connects smart bins, waste collection and recycling into one platform. Smart bins report their fill level and waste type. The company collects only the bins that need it, along optimized routes. Customers earn a share of the value of the recyclable materials found in their waste and can spend it in the ReUcle shop. Recovered materials are resold to the public and to recycling companies through a marketplace.

The system is built as 12 Java microservices. Each one is packaged as its own Docker image, tested in CI, analysed by SonarQube, pushed to GitHub Container Registry, and deployed to AWS EC2 (Docker Compose) and Kubernetes (Minikube). Prometheus and Grafana monitor everything.

**Demo video:** https://drive.google.com/file/d/1CwS8EhaV3hP61M9JIQHKYeH4DYOu6Db3/view?usp=drive_link

---

## Team

| Member | GitHub | Services owned |
|---|---|---|
| Moaz Mahmoud Gaber | [@Moaz1117](https://github.com/Moaz1117) | user-service, bin-service |
| Omar Tamer Abdullah | [@omarmiro681](https://github.com/omarmiro681) | collection-service, fleet-service |
| Yassin Nader Ahmed | [@yassinnaader](https://github.com/yassinnaader) | material-service, inventory-service |
| Ziad Mohamed Farouk | [@Ziad172](https://github.com/Ziad172) | reward-service, payment-service |
| Ahmed Tharwat Abdelhamed | [@AhmedTharwetabdelhamed253](https://github.com/AhmedTharwetabdelhamed253) | shop-service, marketplace-service |
| Mostafa Ibrahim Elbhray | [@mostafaelbhary](https://github.com/mostafaelbhary) | analytics-service, notification-service |

---

## Architecture

### Container diagram
Each container is one Docker image and one Kubernetes Deployment.

![Container diagram](docs/diagrams/container.png)

### Component diagram
![Component diagram](docs/diagrams/component.png)

### Deployment diagram
![Deployment diagram](docs/diagrams/deployment.png)

### Activity diagram (bin collection)
![Activity diagram](docs/diagrams/activity.png)

### Services

| Service | Port (compose) | What it does | Main endpoints |
|---|---|---|---|
| user-service | 3001 | Registration, email verification, login, audit log | `POST /users/register`, `/users/verify`, `/users/login`, `GET /users` |
| bin-service | 3002 | Smart bin registration and sensor readings | `POST /bins`, `/readings`, `GET /bins/needing-collection` |
| collection-service | 3003 | Pickup scheduling and tracking | `POST /pickups`, `/dispatch`, `/complete` |
| fleet-service | 3004 | Vehicles, driver dispatch and loads | `GET /vehicles/available`, `POST /vehicles/dispatch`, `/vehicles/load`, `/vehicles/return` |
| material-service | 3005 | Material catalogue and reward value per kg | `GET /materials`, `/materials/reward` |
| inventory-service | 3006 | Stock of recovered materials | `GET /inventory`, `POST /inventory/deposit`, `/inventory/dispatch` |
| reward-service | 3007 | Customer wallets, credit and redeem points | `POST /rewards/credit`, `/rewards/redeem`, `GET /rewards/wallet` |
| payment-service | 3008 | Payments and refunds (gateway in test mode) | `POST /payments`, `/payments/refund` |
| shop-service | 3009 | Spend reward points on items (calls reward-service) | `GET /shop/items`, `POST /shop/orders`, `/shop/orders/fulfill`, `/shop/orders/cancel` |
| marketplace-service | 3010 | Sell recovered materials to buyers and recyclers | `GET /listings`, `POST /listings/create`, `/listings/reserve`, `/listings/purchase` |
| analytics-service | 3011 | Bin fill prediction and urgent-pickup detection | `GET /analytics/predict`, `/analytics/urgent`, `POST /analytics/readings` |
| notification-service | 3012 | Email/SMS/push notifications (simulated gateway) | `POST /notifications/send`, `GET /notifications` |

Every service also exposes `/health`, `/ready`, `/info` and `/metrics` (Prometheus format).

For the demo, services keep their data in memory and start with seeded data (materials, shop items, vehicles V1 and V2, a sample listing, and the logins `admin@reucle.com` / `admin123` and `customer@reucle.com` / `demo123`). The payment gateway and the email/SMS sender are simulated and log to the container output.

---

## Tech stack

| Area | Tools |
|---|---|
| Services | Java 17, JDK built-in HTTP server |
| Testing | JUnit 5, Mockito, JaCoCo coverage |
| Code quality | SonarQube (SonarCloud) with quality gate |
| Containers | Docker (one shared multi-stage Dockerfile), Docker Compose |
| Registry | GitHub Container Registry (GHCR) |
| CI/CD | GitHub Actions, Jenkins (Jenkinsfile) |
| Orchestration | Kubernetes (Minikube) |
| Cloud | AWS EC2 (t3.medium, us-east-1) |
| Monitoring | Prometheus (with ServiceDown alert), Grafana dashboard |
| Demo UI | Static HTML page served by nginx, proxying to each service |

---

## Folder structure

```
reucle/
├── README.md
├── Dockerfile                  # one image definition for every service (--build-arg SERVICE=...)
├── docker-compose.yml          # local: builds all services from source + UI + monitoring
├── docker-compose.ec2.yml      # EC2: pulls the GHCR images by IMAGE_TAG
├── Jenkinsfile                 # Jenkins pipeline
├── sonar-project.properties
├── .env.example                # copy to .env
├── .github/workflows/ci.yml    # GitHub Actions pipeline
├── services/                   # one folder per microservice (Maven project + JUnit tests)
│   ├── user-service/
│   ├── bin-service/
│   ├── collection-service/
│   ├── fleet-service/
│   ├── material-service/
│   ├── inventory-service/
│   ├── reward-service/
│   ├── payment-service/
│   ├── shop-service/
│   ├── marketplace-service/
│   ├── analytics-service/
│   └── notification-service/
├── runtime/                    # HTTP wiring for each service
│   ├── common/                 # ServiceServer (/health, /metrics, routing) and Json helper
│   └── <service>/App.java      # exposes that service's logic over HTTP
├── ui/                         # demo console page and nginx config
├── k8s/                        # namespace, config/secret, 12 deployments + services, monitoring
├── monitoring/                 # Prometheus config and alerts, Grafana datasource and dashboard
├── scripts/                    # deploy.ps1 (Minikube), demo.sh (scripted walkthrough)
├── infra/postgres/             # database init script
└── docs/diagrams/              # architecture diagrams
```

---

## How to run

### Docker Compose (local)

Requirements: Docker Desktop. Run these from the repository folder (the one that contains `docker-compose.yml`).

```bash
cp .env.example .env            # Windows PowerShell: copy .env.example .env
docker compose up -d --build
docker compose ps               # 15 containers should be Up
```

| What | URL |
|---|---|
| Demo UI (every feature, step by step) | http://localhost:8080 |
| Services | http://localhost:3001 to http://localhost:3012 |
| Grafana (admin / password from `.env`) | http://localhost:3000 |
| Prometheus | http://localhost:9090 |

Optional scripted walkthrough of the whole flow: `sh scripts/demo.sh`

Stop with `docker compose down`.

### Kubernetes (Minikube)

Requirements: Docker Desktop, Minikube, kubectl.

On Windows, run the whole setup with one script:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/deploy.ps1
```

Or step by step:

```bash
minikube start --cpus=4 --memory=4096
# build each image and load it into Minikube (repeat for all 12 services)
docker build --build-arg SERVICE=user-service -t reucle/user-service:v1 .
minikube image load reucle/user-service:v1

kubectl apply -f k8s/
kubectl -n reucle wait --for=condition=available deployment --all --timeout=300s
kubectl -n reucle get pods,svc
```

Grafana is on NodePort 30030 and Prometheus on 30090 (`minikube service -n reucle grafana`), or use port-forwarding:

```bash
kubectl -n reucle port-forward svc/grafana 3000:3000
kubectl -n reucle port-forward svc/prometheus 9090:9090
```

Scaling, rolling update and rollback:

```bash
kubectl -n reucle scale deployment user-service --replicas=3
docker build --build-arg SERVICE=user-service --build-arg VERSION=v2 -t reucle/user-service:v2 .
minikube image load reucle/user-service:v2
kubectl -n reucle set image deployment/user-service app=reucle/user-service:v2
kubectl -n reucle rollout status deployment/user-service
kubectl -n reucle rollout undo deployment/user-service
```

Fault test: `kubectl -n reucle scale deployment shop-service --replicas=0` fires the `ServiceDown` alert in Prometheus and shows 0 on the Grafana dashboard. Scale it back to 1 to recover.

### Unit tests

Requirements: JDK 17 and Maven.

```bash
mvn -f services/user-service/pom.xml test jacoco:report
```

Replace `user-service` with any service name.

---

## CI/CD pipeline

The GitHub Actions pipeline (`.github/workflows/ci.yml`) runs on every push and pull request to `main` and `develop`:

| Stage | What happens |
|---|---|
| 1. Unit tests and coverage | A matrix job runs `mvn clean test jacoco:report` for all 12 services in parallel on JDK 17 and uploads the classes and JaCoCo reports. |
| 2. SonarQube analysis | Collects the sources, tests, binaries and coverage of every service and runs the SonarCloud scan with its quality gate (blocking on `main`). |
| 3. Build and push images | Pushes only. Builds each service from the shared Dockerfile and pushes it to GHCR as `ghcr.io/moaz1117/reucle-<service>:sha-<commit>` and `:<branch>`. |
| 4. Deploy to AWS EC2 | Pushes to `main`/`develop` only, after **manual approval** in the `production` environment. Copies `docker-compose.ec2.yml`, `monitoring/` and `ui/` to the server, pulls the new images and restarts the stack, then checks `http://localhost:3002/health`. |

The same stages (checkout, unit tests and coverage, SonarQube quality gate, build and push images) are also defined for Jenkins in the `Jenkinsfile`.

Required repository secrets for the deploy stage: `EC2_HOST`, `EC2_SSH_KEY`, `GRAFANA_PASSWORD`. The EC2 security group must allow inbound TCP on the ports you want to reach from outside: 3002 (health check), 8080 (demo UI), 3000 (Grafana) and 9090 (Prometheus).
