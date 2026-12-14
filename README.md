# OUSL Student API

A Student Management REST API built with **Spring Boot 4.2.0** (Java 17), packaged as a **Docker** image, deployed on **AWS** and delivered through a **GitHub Actions DevSecOps pipeline**.

| | |
|---|---|
| **Live UI** | http://13.239.109.44:8080 (AWS EC2, Elastic IP) |
| **Health** | http://13.239.109.44:8080/actuator/health |
| **Registry** | `819435237687.dkr.ecr.ap-southeast-2.amazonaws.com/student-api` |
| **Region** | ap-southeast-2 (Sydney) |

---

## 1. What it does

- Full CRUD over student records (name, course) persisted in **PostgreSQL**
- Single-page web UI served at `/` (search, sort, filter, bulk delete, CSV export)
- Health endpoint for the app, the database connection and SSL chain validation
- Container image built in CI, scanned for CVEs and published to Amazon ECR

## 2. Architecture

| Component | Detail |
|---|---|
| VPC | `ousl-vpc` 10.0.0.0/16, internet gateway `ousl-igw` |
| Public subnet | `ousl-public-1a` 10.0.1.0/24 (EC2) |
| Private subnets | `ousl-private-1a` 10.0.2.0/24, `ousl-private-1b` 10.0.3.0/24 (RDS subnet group) |
| Route tables | `ousl-public-rt` (0.0.0.0/0 to IGW), `ousl-private-rt` (local only) |
| Security groups | `App-SG`: 22 (My IP), 8080 (world). `DB-SG`: 5432 from `App-SG` only |
| Database | RDS PostgreSQL 16, no public access, `rds.force_ssl = 1` via `ousl-pg16-ssl` |

![AWS architecture](docs/images/aws%20architechture.png)

## 3. Tech stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 4.2.0 (WebMVC, Data JPA, Actuator) |
| Database | PostgreSQL 16 (RDS in AWS, Docker locally) |
| Build | Maven 3.9 wrapper (`mvnw` / `mvnw.cmd`) |
| Container | Multi-stage Dockerfile, `eclipse-temurin:17-jre-alpine`, non-root user `appuser` |
| CI/CD | GitHub Actions, SonarCloud (SAST), Trivy (CVE scan), Amazon ECR |
| Hosting | EC2 (Amazon Linux 2023) + Elastic IP |

## 4. API

| Method | Path | Description |
|---|---|---|
| GET | `/api/students` | List all students |
| GET | `/api/students/{id}` | Get one student (404 if missing) |
| POST | `/api/students` | Create a student |
| PUT | `/api/students/{id}` | Update a student |
| DELETE | `/api/students/{id}` | Delete a student (204) |
| GET | `/actuator/health` | App, DB and SSL health |
| GET | `/` | Web UI |

Request body:
```json
{"name": "Nimal Perera", "course": "EEI6369 Cloud Computing"}
```

Example:
```bash
curl -X POST http://localhost:8080/api/students \
  -H "Content-Type: application/json" \
  -d '{"name":"Nimal Perera","course":"EEI6369 Cloud Computing"}'
```

## 5. Configuration

`application.yaml` reads environment variables (defaults in brackets):

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST` | localhost | RDS endpoint |
| `DB_PORT` | 5432 | PostgreSQL port |
| `DB_NAME` | ousldb | Database name |
| `DB_USER` | postgres | Database user |
| `DB_PASSWORD` | postgres | Database password |

## 6. Run locally

```bash
# 1. a local PostgreSQL
docker run -d --name pg-local -p 5432:5432 \
  -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=ousldb postgres:16

# 2. the application (Maven wrapper, no Maven install needed)
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run

# 3. open the UI
# http://localhost:8080
```

Tests: `./mvnw verify` (4 Mockito unit tests for the controller).

## 7. Container

```bash
docker build -t student-api:local .
docker run -d -p 8080:8080 -e DB_HOST=host.docker.internal student-api:local
```

The Dockerfile is multi-stage: stage 1 compiles with Maven + JDK 17, stage 2 copies only the jar into a slim JRE image and switches to the unprivileged user `appuser`.

## 8. CI/CD pipeline

`.github/workflows/devsecops.yml` runs on every push and pull request to `main`:

| # | Job | What it does |
|---|---|---|
| 1 | `build-test-analyze` | `mvn verify` (compile + tests), SonarCloud analysis |
| 2 | `security-scan` | `docker build`, Trivy scan, **fails on CRITICAL** |
| 3 | `push-to-ecr` | AWS login, build and push `student-api:<7-char commit sha>` |

Required GitHub secrets: `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_REGION`, `SONAR_TOKEN`, `SONAR_ORGANIZATION`, `SONAR_PROJECT_KEY`.

Images are tagged with the short commit SHA, so every deployed image maps to exactly one commit.

![DevSecOps pipeline](docs/images/devsecops%20pipeline.png)

## 8a. UI walkthrough

Recorded against the deployed instance. The GIFs animate on the GitHub README and in Word/PowerPoint:

**1. Add a student**
![Add process](docs/gifs/1_add_process.gif)

**2. Edit a student**
![Edit process](docs/gifs/2_edit_process.gif)

**3. Filter by course**
![Filter by course](docs/gifs/3_filter_by_course_process.gif)

**4. Delete a student**
![Delete process](docs/gifs/4_delete_process.gif)

## 8b. Diagrams

![Security group chaining](docs/images/security%20group%20%20chaining.png)

The two security groups are chained: `App-SG` (EC2) is the only allowed source for `DB-SG` (RDS), so the database is unreachable from anywhere except the application tier.

PlantUML sources kept in `docs/diagrams/` (open them in https://editor.plantuml.com or export as PNG for the report):

| Diagram | File | What it shows |
|---|---|---|
| Architecture | `docs/diagrams/01-architecture.puml` | VPC, subnets, IGW, security groups, EC2, RDS, ECR, GitHub |
| CI/CD flow | `docs/diagrams/02-cicd.puml` | The three pipeline jobs and where the image lands |
| Security groups | `docs/diagrams/03-security-groups.puml` | Chaining: App-SG is the only source for DB-SG |
| Entity | `docs/diagrams/04-er.puml` | The `student` table schema |

## 9. Deploy on EC2

```bash
# on the instance (has an IAM role with AmazonEC2ContainerRegistryReadOnly)
aws ecr get-login-password --region ap-southeast-2 | \
  sudo docker login --username AWS --password-stdin 819435237687.dkr.ecr.ap-southeast-2.amazonaws.com

sudo docker pull 819435237687.dkr.ecr.ap-southeast-2.amazonaws.com/student-api:<sha>
sudo docker run -d --name student-api -p 8080:8080 \
  -e DB_HOST=<rds-endpoint> -e DB_NAME=ousldb -e DB_USER=postgres -e DB_PASSWORD=<password> \
  819435237687.dkr.ecr.ap-southeast-2.amazonaws.com/student-api:<sha>

curl http://localhost:8080/actuator/health
```

An **Elastic IP** is associated with the instance so the public URL survives stop/start.

## 10. Cost notes (FinOps)

| Resource | Costs while running | When idle |
|---|---|---|
| EC2 instance | Instance-hours | Stop the instance |
| Elastic IP | Free while attached to a running instance | Small hourly charge if the instance is stopped |
| Public IPv4 | Hourly | Released with the instance stop |
| RDS | Instance-hours | Stop temporarily (auto-restarts after 7 days) |
| ECR storage | Per GB-month | Delete images at teardown |
| VPC, subnets, IGW, route tables, security groups | Free | - |

## 11. Project structure

```
student-api/
  .github/workflows/devsecops.yml   # 3-job CI pipeline
  .mvn/wrapper/maven-wrapper.properties
  mvnw / mvnw.cmd                  # Maven wrapper
  Dockerfile                       # multi-stage, non-root
  pom.xml                          # Spring Boot 4.2.0, Java 17
  README.md
  src/main/java/lk/ousl/studentapi/
    StudentApiApplication.java
    Student.java                   # JPA entity -> table student
    StudentRepository.java         # Spring Data JPA
    StudentController.java         # REST endpoints
  src/main/resources/
    application.yaml
    static/index.html              # the UI
  src/test/java/lk/ousl/studentapi/StudentControllerTest.java
  src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker
  docs/gifs/                       # UI walkthrough GIFs (used in this README)
  docs/diagrams/                   # PlantUML sources for the report
```

## 12. Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| SSH connection timed out | Security group allows an old IP | App-SG port 22 -> source **My IP** |
| `UNPROTECTED PRIVATE KEY FILE` | Key file permissions | `icacls key.pem /inheritance:r /grant:r "%USERNAME%:R"` |
| Container exits: "Unable to determine Dialect" | Wrong `DB_PASSWORD` / DB unreachable | Check `docker inspect` env and DB-SG |
| HTTP 429 from Maven Central in CI | Rate limiting | Maven Central mirror + wagon retries in the workflow |
| Trivy action not found | Invalid action tag | Pin `aquasecurity/trivy-action@v0.36.0` |
