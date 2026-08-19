# 🚆 MyTrip — Train Booking & Travel Planning Platform

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-orange?style=for-the-badge&logo=openjdk" alt="Java"/>
  <img src="https://img.shields.io/badge/Spring%20Boot-3.x-brightgreen?style=for-the-badge&logo=springboot" alt="Spring Boot"/>
  <img src="https://img.shields.io/badge/Microservices-Architecture-blue?style=for-the-badge" alt="Microservices"/>
  <img src="https://img.shields.io/badge/AWS-Deployed-orange?style=for-the-badge&logo=amazonaws" alt="AWS"/>
  <img src="https://img.shields.io/badge/License-MIT-lightgrey?style=for-the-badge" alt="License"/>
</p>

<p align="center">
  <b>MyTrip</b> is a microservices-based train travel platform that lets users search trains, check live
  seat availability, book tickets, and track PNR status — powered by real-time data from the
  <b>IRCTC API</b> and deployed on <b>AWS</b>.
</p>

---

## 📌 Table of Contents

- [Overview](#-overview)
- [Architecture](#-architecture)
- [Microservices](#-microservices)
- [Tech Stack](#-tech-stack)
- [Request Flow](#-request-flow-search--book-a-train)
- [AWS Deployment Architecture](#-aws-deployment-architecture)
- [Project Structure](#-project-structure)
- [Getting Started](#-getting-started)
- [Environment Variables](#-environment-variables)
- [API Endpoints](#-api-endpoints)
- [Running with Docker](#-running-with-docker)
- [CI/CD Pipeline](#-cicd-pipeline)
- [Roadmap](#-roadmap)
- [Contributing](#-contributing)
- [License](#-license)

---

## 🌍 Overview

MyTrip is built as a **distributed microservices system** using **Spring Boot** and **Spring Cloud**.
Each service owns a single responsibility (search, booking, user, payment, notification) and
communicates over REST APIs, coordinated through an API Gateway and a Service Registry (Eureka).

Live train, seat availability, and PNR data are fetched from the **IRCTC API** via a dedicated
**Train Data Service**, which abstracts and caches third-party calls so the rest of the system never
talks to IRCTC directly.

The entire stack is containerized with **Docker** and deployed on **AWS** using **ECS/EKS**, **RDS**,
**ElastiCache**, and **API Gateway + ALB** for scalability and fault isolation.

---

## 🏗 Architecture

```mermaid
flowchart TB
    subgraph Client["📱 Clients"]
        WEB[Web App]
        MOB[Mobile App]
    end

    subgraph Edge["🌐 Edge Layer"]
        GW["API Gateway<br/>(Spring Cloud Gateway)"]
        AUTH["Auth Filter / JWT"]
    end

    subgraph Discovery["🧭 Service Discovery"]
        EUREKA["Eureka Server"]
        CONFIG["Spring Cloud Config Server"]
    end

    subgraph Services["⚙️ Microservices"]
        USER["User Service"]
        SEARCH["Train Search Service"]
        TRAINDATA["Train Data Service<br/>(IRCTC Integration)"]
        BOOKING["Booking Service"]
        PAYMENT["Payment Service"]
        NOTIFY["Notification Service"]
    end

    subgraph Messaging["📨 Async Messaging"]
        KAFKA["Kafka / SQS"]
    end

    subgraph Data["🗄 Data Layer"]
        DB1[(User DB<br/>PostgreSQL)]
        DB2[(Booking DB<br/>PostgreSQL)]
        CACHE[(Redis Cache)]
    end

    subgraph External["🚉 External"]
        IRCTC["IRCTC API"]
    end

    WEB --> GW
    MOB --> GW
    GW --> AUTH
    AUTH --> USER
    AUTH --> SEARCH
    AUTH --> BOOKING
    AUTH --> PAYMENT

    USER -.register/discover.-> EUREKA
    SEARCH -.register/discover.-> EUREKA
    TRAINDATA -.register/discover.-> EUREKA
    BOOKING -.register/discover.-> EUREKA
    PAYMENT -.register/discover.-> EUREKA
    NOTIFY -.register/discover.-> EUREKA

    SEARCH --> TRAINDATA
    TRAINDATA --> CACHE
    TRAINDATA --> IRCTC

    BOOKING --> TRAINDATA
    BOOKING --> DB2
    BOOKING --> KAFKA
    PAYMENT --> KAFKA
    KAFKA --> NOTIFY

    USER --> DB1

    CONFIG -.config.-> Services
```

---

## 🧩 Microservices

| Service | Responsibility | Port (default) |
|---|---|---|
| **api-gateway** | Single entry point, routing, rate limiting, JWT validation | `8080` |
| **eureka-server** | Service registry & discovery | `8761` |
| **config-server** | Centralized externalized configuration | `8888` |
| **user-service** | Signup/login, profile, JWT issuance | `8081` |
| **train-search-service** | Route search, filters, fare comparison | `8082` |
| **train-data-service** | Wraps IRCTC API — live availability, PNR, schedules, caching | `8083` |
| **booking-service** | Seat locking, ticket creation, booking history | `8084` |
| **payment-service** | Payment orchestration, refunds, wallet integration | `8085` |
| **notification-service** | Email/SMS/push notifications via Kafka events | `8086` |

Each service is an independently deployable Spring Boot application with its own database
(**Database-per-Service** pattern), exposing a versioned REST API (`/api/v1/...`).

---

## 🛠 Tech Stack

**Backend**
- Java 17, Spring Boot 3.x, Spring Cloud (Gateway, Eureka, Config, OpenFeign)
- Spring Data JPA, Spring Security + JWT
- Resilience4j (Circuit Breaker, Retry, Rate Limiter)
- Kafka / Amazon SQS for async events

**Data & Cache**
- PostgreSQL (per-service databases)
- Redis (IRCTC response caching, seat-availability TTL cache)

**External Integration**
- IRCTC API (train schedules, live seat availability, PNR status)

**DevOps / Cloud (AWS)**
- Docker, Amazon ECR
- Amazon ECS (Fargate) / EKS for container orchestration
- Application Load Balancer + Amazon API Gateway
- Amazon RDS (PostgreSQL), Amazon ElastiCache (Redis)
- Amazon SQS / MSK for messaging
- AWS CloudWatch for logs & metrics
- AWS Secrets Manager for credentials
- GitHub Actions / Jenkins for CI/CD

---

## 🔁 Request Flow: Search & Book a Train

```mermaid
sequenceDiagram
    actor U as User
    participant GW as API Gateway
    participant SS as Search Service
    participant TD as Train Data Service
    participant CH as Redis Cache
    participant IR as IRCTC API
    participant BK as Booking Service
    participant PM as Payment Service
    participant NT as Notification Service

    U->>GW: GET /api/v1/trains?from=BPL&to=DEL&date=2026-09-01
    GW->>SS: Route request (JWT verified)
    SS->>TD: Fetch live availability
    TD->>CH: Check cache
    alt Cache miss
        TD->>IR: Call IRCTC API
        IR-->>TD: Train list + seat availability
        TD->>CH: Store with TTL
    end
    TD-->>SS: Availability data
    SS-->>GW: Train results
    GW-->>U: 200 OK - Train list

    U->>GW: POST /api/v1/bookings (train, seat, passengers)
    GW->>BK: Create booking (PENDING)
    BK->>TD: Re-validate seat via IRCTC
    TD-->>BK: Seat confirmed
    BK->>PM: Initiate payment
    PM-->>BK: Payment SUCCESS
    BK->>BK: Confirm booking, generate PNR
    BK-->>GW: 201 Created - Booking confirmed
    GW-->>U: Ticket + PNR

    BK-->>NT: Publish BookingConfirmed event (Kafka)
    NT-->>U: Email/SMS confirmation
```

---

## ☁️ AWS Deployment Architecture

```mermaid
flowchart TB
    subgraph Internet
        USR[Users]
    end

    subgraph AWS["AWS Cloud (VPC)"]
        R53["Route 53"]
        CF["CloudFront CDN"]
        ALB["Application Load Balancer"]
        APIGW["Amazon API Gateway"]

        subgraph ECS["ECS Fargate Cluster"]
            GWSVC["api-gateway"]
            EURSVC["eureka-server"]
            USVC["user-service"]
            SSVC["train-search-service"]
            TSVC["train-data-service"]
            BSVC["booking-service"]
            PSVC["payment-service"]
            NSVC["notification-service"]
        end

        RDS[("Amazon RDS<br/>PostgreSQL Multi-AZ")]
        REDIS[("ElastiCache<br/>Redis")]
        SQS["Amazon SQS / MSK"]
        SECRETS["Secrets Manager"]
        CW["CloudWatch<br/>Logs & Alarms"]
        ECR["Amazon ECR<br/>(Docker Images)"]
    end

    IRCTC["🚉 IRCTC API"]

    USR --> R53 --> CF --> ALB --> APIGW --> GWSVC
    GWSVC --> USVC & SSVC & BSVC & PSVC
    SSVC --> TSVC
    TSVC --> REDIS
    TSVC -->|HTTPS| IRCTC
    BSVC --> RDS
    USVC --> RDS
    BSVC --> SQS --> NSVC
    ECS -.discovers.-> EURSVC
    ECS -.reads secrets.-> SECRETS
    ECS -.logs/metrics.-> CW
    ECR -.deploy image.-> ECS
```

> Services scale independently via **ECS Service Auto Scaling** based on CPU/memory and request
> count; the `train-data-service` scales separately since it is the most IRCTC-traffic-sensitive
> component.

---

## 📁 Project Structure

```
mytrip/
├── api-gateway/
├── eureka-server/
├── config-server/
├── user-service/
├── train-search-service/
├── train-data-service/
│   ├── src/main/java/.../irctc/       # IRCTC client (Feign/RestTemplate)
│   ├── src/main/java/.../cache/       # Redis caching layer
│   └── src/main/resources/application.yml
├── booking-service/
├── payment-service/
├── notification-service/
├── docker-compose.yml
├── infra/
│   ├── ecs-task-definitions/
│   └── terraform/                     # AWS infra as code
└── README.md
```

---

## 🚀 Getting Started

### Prerequisites
- Java 17+
- Maven 3.9+
- Docker & Docker Compose
- PostgreSQL 15 (or use the provided Docker Compose)
- IRCTC API credentials (`IRCTC_API_KEY`)

### Local Setup

```bash
# 1. Clone the repository
git clone https://github.com/<your-username>/mytrip.git
cd mytrip

# 2. Start infra dependencies (Postgres, Redis, Kafka)
docker-compose up -d postgres redis kafka

# 3. Start core platform services (in order)
cd eureka-server && mvn spring-boot:run &
cd config-server && mvn spring-boot:run &

# 4. Start domain services
cd user-service && mvn spring-boot:run &
cd train-data-service && mvn spring-boot:run &
cd train-search-service && mvn spring-boot:run &
cd booking-service && mvn spring-boot:run &
cd payment-service && mvn spring-boot:run &
cd notification-service && mvn spring-boot:run &

# 5. Start the gateway last
cd api-gateway && mvn spring-boot:run
```

Eureka dashboard: `http://localhost:8761`
Gateway base URL: `http://localhost:8080`

---

## 🔑 Environment Variables

Set these per service (or centrally via `config-server` / AWS Secrets Manager):

| Variable | Description |
|---|---|
| `IRCTC_API_BASE_URL` | Base URL of the IRCTC API provider |
| `IRCTC_API_KEY` | API key / RapidAPI key for IRCTC access |
| `SPRING_DATASOURCE_URL` | JDBC URL for the service's database |
| `SPRING_DATASOURCE_USERNAME` / `PASSWORD` | DB credentials |
| `REDIS_HOST` / `REDIS_PORT` | Redis cache connection |
| `JWT_SECRET` | Secret key for signing JWT tokens |
| `KAFKA_BOOTSTRAP_SERVERS` | Kafka/MSK broker endpoints |
| `EUREKA_URI` | Eureka server URL for registration |

---

## 📡 API Endpoints (via API Gateway)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/v1/auth/register` | Register a new user |
| `POST` | `/api/v1/auth/login` | Login, returns JWT |
| `GET` | `/api/v1/trains?from=&to=&date=` | Search trains between stations |
| `GET` | `/api/v1/trains/{trainNo}/availability` | Live seat availability (IRCTC) |
| `GET` | `/api/v1/pnr/{pnrNumber}` | PNR status lookup (IRCTC) |
| `POST` | `/api/v1/bookings` | Create a new booking |
| `GET` | `/api/v1/bookings/{id}` | Get booking details |
| `POST` | `/api/v1/payments/{bookingId}` | Process payment for a booking |
| `GET` | `/api/v1/users/me` | Get logged-in user profile |

---

## 🐳 Running with Docker

```bash
# Build all service images
docker-compose build

# Run the full stack
docker-compose up
```

`docker-compose.yml` spins up all microservices along with PostgreSQL, Redis, Kafka, Eureka, and
the Config Server, wired together on a shared bridge network.

---

## 🔄 CI/CD Pipeline

```mermaid
flowchart LR
    A[Push to GitHub] --> B[GitHub Actions Build & Test]
    B --> C[Build Docker Image]
    C --> D[Push to Amazon ECR]
    D --> E[Deploy to ECS Fargate]
    E --> F[Health Check via ALB]
    F --> G[CloudWatch Monitoring]
```

Each service has its own pipeline stage so individual microservices can be built, tested, and
deployed independently without redeploying the entire platform.

---

## 🗺 Roadmap

- [ ] Add GraphQL gateway option alongside REST
- [ ] Multi-region deployment for disaster recovery
- [ ] Seat-map visual selection in booking flow
- [ ] Rate-limiting per user tier (Resilience4j + Redis)
- [ ] Migrate messaging fully to Amazon MSK

---

## 🤝 Contributing

1. Fork the repo
2. Create a feature branch (`git checkout -b feature/xyz`)
3. Commit your changes (`git commit -m "Add xyz"`)
4. Push and open a Pull Request

---

## 📄 License

Distributed under the **MIT License**. See `LICENSE` for more information.

---

<p align="center">Made with ☕ and Spring Boot — happy travels 🚆</p>
