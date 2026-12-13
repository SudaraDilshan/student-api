# OUSL Student API

Spring Boot REST API for student management, containerized with Docker and deployed on AWS (EC2 + RDS PostgreSQL), with a GitHub Actions DevSecOps pipeline (SonarCloud, Trivy, Amazon ECR).

## Architecture

```
Browser / Postman
      |
      | HTTP :8080
      v
EC2 instance (public subnet 10.0.1.0/24)
  Docker container -> Spring Boot API
      |
      | JDBC :5432 (allowed only from app-sg)
      v
Amazon RDS PostgreSQL (private subnets 10.0.2.0/24, 10.0.3.0/24)
```

## Endpoints

| Method | Path | Description |
|---|---|---|
| GET | `/api/students` | List all students |
| GET | `/api/students/{id}` | Get one student |
| POST | `/api/students` | Create a student |
| PUT | `/api/students/{id}` | Update a student |
| DELETE | `/api/students/{id}` | Delete a student |
| GET | `/actuator/health` | App and database health |
| GET | `/` | Simple web UI |

Sample body:
```json
{"name": "Sachintha", "course": "Cloud Computing"}
```

## Configuration

`application.yaml` reads environment variables (defaults in brackets):

| Variable | Default | Purpose |
|---|---|---|
| `DB_HOST` | localhost | RDS endpoint |
| `DB_PORT` | 5432 | PostgreSQL port |
| `DB_NAME` | ousldb | Database name |
| `DB_USER` | postgres | Database user |
| `DB_PASSWORD` | postgres | Database password |

## Run locally

```bash
docker run -d --name local-pg -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=ousldb -p 5432:5432 postgres:16
mvn spring-boot:run
```

Open http://localhost:8080/

## Build the container

```bash
docker build -t student-api:v1 .
docker run -d -p 8080:8080 -e DB_HOST=host.docker.internal student-api:v1
```

The image is multi-stage (Maven build, then JRE Alpine runtime) and runs as the non-root user `appuser`.

## CI/CD

On every push to `main`, `.github/workflows/devsecops.yml` runs:

1. Build and unit test (Maven)
2. SonarCloud static analysis with quality gate
3. Docker image build, tagged with the commit SHA
4. Trivy vulnerability scan (fails on critical CVEs)
5. Push to Amazon ECR

Required GitHub secrets: `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `SONAR_TOKEN`. Variable: `AWS_REGION`.
