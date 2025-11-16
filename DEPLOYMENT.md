# Deployment Guide

This guide covers deploying the Typeahead Autocomplete System to various environments.

## Table of Contents

1. [Local Development](#local-development)
2. [Docker Deployment](#docker-deployment)
3. [Kubernetes Deployment](#kubernetes-deployment)
4. [AWS Deployment](#aws-deployment)
5. [Production Checklist](#production-checklist)

## Local Development

### Prerequisites

- Java 21
- Maven 3.8+
- Docker Desktop

### Setup Steps

1. **Start Dependencies**:
```bash
docker-compose up -d mongodb redis zookeeper kafka
```

2. **Build Application**:
```bash
mvn clean package
```

3. **Run Application**:
```bash
java -jar target/typeahead-system-1.0.0.jar
```

4. **Verify**:
```bash
curl http://localhost:8080/actuator/health
```

## Docker Deployment

### Build Docker Image

Create `Dockerfile`:
```dockerfile
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

COPY target/typeahead-system-1.0.0.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
```

Build:
```bash
docker build -t typeahead-system:1.0.0 .
```

### Run with Docker Compose

```bash
docker-compose up -d
```

This starts all services including the application.

## Kubernetes Deployment

### Prerequisites

- Kubernetes cluster (1.25+)
- kubectl configured
- Helm 3+ (optional)

### Deploy to Kubernetes

1. **Create Namespace**:
```bash
kubectl create namespace typeahead
```

2. **Deploy Dependencies**:
```bash
# MongoDB
helm install mongodb bitnami/mongodb \
  --namespace typeahead \
  --set auth.enabled=false

# Redis
helm install redis bitnami/redis \
  --namespace typeahead \
  --set auth.enabled=false

# Kafka
helm install kafka bitnami/kafka \
  --namespace typeahead
```

3. **Deploy Application**:

Create `k8s/deployment.yaml`:
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: typeahead
  namespace: typeahead
spec:
  replicas: 3
  selector:
    matchLabels:
      app: typeahead
  template:
    metadata:
      labels:
        app: typeahead
    spec:
      containers:
      - name: typeahead
        image: typeahead-system:1.0.0
        ports:
        - containerPort: 8080
        env:
        - name: SPRING_DATA_MONGODB_URI
          value: "mongodb://mongodb:27017/typeahead"
        - name: SPRING_DATA_REDIS_HOST
          value: "redis-master"
        - name: SPRING_KAFKA_BOOTSTRAP_SERVERS
          value: "kafka:9092"
        resources:
          requests:
            memory: "4Gi"
            cpu: "2"
          limits:
            memory: "8Gi"
            cpu: "4"
        livenessProbe:
          httpGet:
            path: /actuator/health
            port: 8080
          initialDelaySeconds: 60
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /actuator/health
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 5
---
apiVersion: v1
kind: Service
metadata:
  name: typeahead-service
  namespace: typeahead
spec:
  selector:
    app: typeahead
  ports:
  - protocol: TCP
    port: 80
    targetPort: 8080
  type: LoadBalancer
---
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: typeahead-hpa
  namespace: typeahead
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: typeahead
  minReplicas: 3
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
```

Apply:
```bash
kubectl apply -f k8s/deployment.yaml
```

4. **Verify Deployment**:
```bash
kubectl get pods -n typeahead
kubectl logs -f deployment/typeahead -n typeahead
```

## AWS Deployment

### Architecture

```
Internet
    ↓
Application Load Balancer
    ↓
ECS/EKS Cluster (3+ instances)
    ├─ ElastiCache Redis
    ├─ DocumentDB (MongoDB compatible)
    └─ Amazon MSK (Kafka)
```

### Step-by-Step Guide

#### 1. Setup Infrastructure

**VPC and Networking**:
```bash
aws ec2 create-vpc --cidr-block 10.0.0.0/16
# Create subnets, route tables, internet gateway
```

**Security Groups**:
- Application: Allow 8080 from ALB
- Redis: Allow 6379 from application
- MongoDB: Allow 27017 from application
- Kafka: Allow 9092 from application

#### 2. Deploy Managed Services

**ElastiCache (Redis)**:
```bash
aws elasticache create-cache-cluster \
  --cache-cluster-id typeahead-redis \
  --engine redis \
  --cache-node-type cache.r6g.large \
  --num-cache-nodes 1 \
  --engine-version 7.0
```

**DocumentDB (MongoDB)**:
```bash
aws docdb create-db-cluster \
  --db-cluster-identifier typeahead-docdb \
  --engine docdb \
  --master-username admin \
  --master-user-password <password>
```

**Amazon MSK (Kafka)**:
```bash
aws kafka create-cluster \
  --cluster-name typeahead-kafka \
  --broker-node-group-info file://broker-info.json \
  --kafka-version 3.5.0
```

#### 3. Deploy Application (ECS)

**Create ECR Repository**:
```bash
aws ecr create-repository --repository-name typeahead-system
```

**Push Image**:
```bash
docker tag typeahead-system:1.0.0 \
  <account>.dkr.ecr.<region>.amazonaws.com/typeahead-system:1.0.0

docker push <account>.dkr.ecr.<region>.amazonaws.com/typeahead-system:1.0.0
```

**Create ECS Task Definition**:
```json
{
  "family": "typeahead-task",
  "networkMode": "awsvpc",
  "containerDefinitions": [{
    "name": "typeahead",
    "image": "<account>.dkr.ecr.<region>.amazonaws.com/typeahead-system:1.0.0",
    "memory": 8192,
    "cpu": 4096,
    "essential": true,
    "portMappings": [{
      "containerPort": 8080,
      "protocol": "tcp"
    }],
    "environment": [
      {"name": "SPRING_DATA_MONGODB_URI", "value": "mongodb://<docdb-endpoint>:27017/typeahead"},
      {"name": "SPRING_DATA_REDIS_HOST", "value": "<redis-endpoint>"},
      {"name": "SPRING_KAFKA_BOOTSTRAP_SERVERS", "value": "<msk-endpoint>:9092"}
    ],
    "logConfiguration": {
      "logDriver": "awslogs",
      "options": {
        "awslogs-group": "/ecs/typeahead",
        "awslogs-region": "<region>",
        "awslogs-stream-prefix": "ecs"
      }
    }
  }]
}
```

**Create ECS Service**:
```bash
aws ecs create-service \
  --cluster typeahead-cluster \
  --service-name typeahead-service \
  --task-definition typeahead-task \
  --desired-count 3 \
  --launch-type FARGATE \
  --load-balancers targetGroupArn=<tg-arn>,containerName=typeahead,containerPort=8080
```

#### 4. Setup Auto Scaling

```bash
aws application-autoscaling register-scalable-target \
  --service-namespace ecs \
  --scalable-dimension ecs:service:DesiredCount \
  --resource-id service/typeahead-cluster/typeahead-service \
  --min-capacity 3 \
  --max-capacity 10

aws application-autoscaling put-scaling-policy \
  --service-namespace ecs \
  --scalable-dimension ecs:service:DesiredCount \
  --resource-id service/typeahead-cluster/typeahead-service \
  --policy-name cpu-scaling-policy \
  --policy-type TargetTrackingScaling \
  --target-tracking-scaling-policy-configuration file://scaling-policy.json
```

#### 5. Configure Monitoring

**CloudWatch Alarms**:
```bash
aws cloudwatch put-metric-alarm \
  --alarm-name typeahead-high-cpu \
  --alarm-description "Alert when CPU exceeds 80%" \
  --metric-name CPUUtilization \
  --namespace AWS/ECS \
  --statistic Average \
  --period 300 \
  --threshold 80 \
  --comparison-operator GreaterThanThreshold \
  --evaluation-periods 2
```

## Production Checklist

### Pre-Deployment

- [ ] Environment variables configured
- [ ] Secrets stored securely (AWS Secrets Manager)
- [ ] Database backups enabled
- [ ] Redis persistence configured
- [ ] SSL/TLS certificates ready
- [ ] DNS records created
- [ ] Monitoring dashboards created
- [ ] Alert rules configured
- [ ] Load testing completed
- [ ] Security scan passed

### Deployment

- [ ] Deploy to staging first
- [ ] Run smoke tests
- [ ] Verify health checks pass
- [ ] Check logs for errors
- [ ] Verify metrics collection
- [ ] Test API endpoints
- [ ] Load sample data
- [ ] Perform canary deployment
- [ ] Monitor error rates
- [ ] Rollback plan ready

### Post-Deployment

- [ ] Verify all instances healthy
- [ ] Check cache hit rates
- [ ] Monitor response times
- [ ] Review logs for issues
- [ ] Verify data persistence
- [ ] Test failover scenarios
- [ ] Update documentation
- [ ] Notify stakeholders

### Rollback Procedure

If issues are detected:

1. **Immediate**:
   ```bash
   kubectl rollout undo deployment/typeahead -n typeahead
   # or
   aws ecs update-service --service typeahead-service --task-definition typeahead-task:<previous>
   ```

2. **Verify**:
   - Check health endpoints
   - Verify functionality
   - Monitor metrics

3. **Investigate**:
   - Collect logs
   - Analyze metrics
   - Identify root cause

## Configuration Management

### Environment-Specific Configs

**Development** (`application-dev.yml`):
```yaml
logging.level.com.typeahead: DEBUG
cache.ttl.minutes: 5
```

**Staging** (`application-staging.yml`):
```yaml
logging.level.com.typeahead: INFO
cache.ttl.minutes: 30
```

**Production** (`application-prod.yml`):
```yaml
logging.level.com.typeahead: WARN
cache.ttl.minutes: 60
```

### Secrets Management

Use environment variables or secret managers:

```bash
# AWS Secrets Manager
aws secretsmanager create-secret \
  --name typeahead/mongodb-uri \
  --secret-string "mongodb://..."

# Access in application
export SPRING_DATA_MONGODB_URI=$(aws secretsmanager get-secret-value \
  --secret-id typeahead/mongodb-uri --query SecretString --output text)
```

## Troubleshooting

### Common Issues

**High Latency**:
- Check cache hit rates
- Review database query performance
- Check network latency
- Verify instance resources

**Memory Issues**:
- Check Trie size
- Review cache sizes
- Adjust JVM heap settings
- Monitor GC logs

**Connection Failures**:
- Verify network security groups
- Check service endpoints
- Review connection pool settings
- Verify credentials

### Useful Commands

**Check logs**:
```bash
kubectl logs -f deployment/typeahead -n typeahead
# or
aws logs tail /ecs/typeahead --follow
```

**Check metrics**:
```bash
kubectl top pods -n typeahead
```

**Restart pods**:
```bash
kubectl rollout restart deployment/typeahead -n typeahead
```

## Maintenance

### Regular Tasks

**Daily**:
- Monitor error rates
- Check disk usage
- Review slow queries

**Weekly**:
- Review metrics trends
- Optimize cache settings
- Update dependencies

**Monthly**:
- Database maintenance
- Backup verification
- Capacity planning review

---

For additional help, consult the main README.md and ARCHITECTURE.md documents.
