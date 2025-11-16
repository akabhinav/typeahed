# Architecture Documentation

## System Architecture Overview

This document provides detailed architecture documentation for the Typeahead Autocomplete System.

## Table of Contents

1. [System Design](#system-design)
2. [Data Flow](#data-flow)
3. [Component Details](#component-details)
4. [Scalability Design](#scalability-design)
5. [Fault Tolerance](#fault-tolerance)
6. [Performance Optimization](#performance-optimization)
7. [Security Considerations](#security-considerations)

## System Design

### Design Goals

1. **Low Latency**: P99 latency < 200ms
2. **High Availability**: 99.99% uptime
3. **Scalability**: Support 100M daily users
4. **Consistency**: Eventual consistency acceptable
5. **Efficiency**: Optimal memory and CPU usage

### Architecture Pattern: Microservice with Sharding

```
┌────────────────────────────────────────────────────────┐
│                    Load Balancer                       │
│              (Nginx / AWS ALB / HAProxy)               │
└───────────────────┬────────────────────────────────────┘
                    │
         ┌──────────┴──────────┐
         ▼                     ▼
┌─────────────────┐   ┌─────────────────┐
│  App Instance 1 │   │  App Instance N │
│                 │   │                 │
│  ┌───────────┐  │   │  ┌───────────┐  │
│  │ Trie      │  │   │  │ Trie      │  │
│  │ Shards    │  │   │  │ Shards    │  │
│  │ (A-Z, #)  │  │   │  │ (A-Z, #)  │  │
│  └───────────┘  │   │  └───────────┘  │
│                 │   │                 │
│  ┌───────────┐  │   │  ┌───────────┐  │
│  │ Caffeine  │  │   │  │ Caffeine  │  │
│  │ L1 Cache  │  │   │  │ L1 Cache  │  │
│  └───────────┘  │   │  └───────────┘  │
└────────┬────────┘   └────────┬────────┘
         │                     │
         └──────────┬──────────┘
                    ▼
         ┌─────────────────────┐
         │   Redis Cluster     │
         │   (L2 Cache)        │
         │   - Master/Replica  │
         │   - Sentinel        │
         └─────────────────────┘
                    │
         ┌──────────┴──────────┐
         ▼                     ▼
┌─────────────────┐   ┌─────────────────┐
│  Kafka Cluster  │   │ MongoDB Cluster │
│  - Topics:      │   │ - Replica Set   │
│    * queries    │   │ - Sharded       │
│    * updates    │   │                 │
└─────────────────┘   └─────────────────┘
```

## Data Flow

### 1. Search Request Flow

```
User Request
    ↓
Rate Limiter (100 req/sec per user)
    ↓
Circuit Breaker (Resilience4j)
    ↓
Check L1 Cache (Caffeine)
    ├─ Hit → Return Result
    └─ Miss
        ↓
    Check L2 Cache (Redis)
        ├─ Hit → Store in L1 → Return Result
        └─ Miss
            ↓
        Query Trie Shard (based on first char)
            ↓
        Get Top K Suggestions
            ↓
        Store in L2 & L1 Caches
            ↓
        Return Result
            ↓
        [Async] Track Query
            ├─ Save to MongoDB
            └─ Publish to Kafka
```

### 2. Daily Update Flow

```
Scheduler (Cron: 2 AM daily)
    ↓
Fetch queries from last 24 hours (MongoDB)
    ↓
Aggregate by query text → Calculate frequencies
    ↓
For each query:
    ├─ If exists in Trie → Update frequency
    └─ If new → Insert into Trie
    ↓
Invalidate affected cache entries (Redis)
    ↓
Clean up old data (> 30 days)
    ↓
Log completion and metrics
```

### 3. Real-Time Update Flow

```
User Search
    ↓
Save to MongoDB (async)
    ↓
Publish to Kafka topic "search-queries"
    ↓
Kafka Consumer picks up event
    ↓
Increment frequency in Trie (+1)
    ↓
Invalidate cache for this prefix
```

## Component Details

### 1. Trie Data Structure

**Location**: `com.typeahead.model.Trie`

**Design**:
- **Sharding**: 27 shards (A-Z + special chars)
- **Thread Safety**: ReadWriteLock per shard
- **Node Structure**:
  ```java
  class TrieNode {
      Map<Character, TrieNode> children;
      boolean isEndOfWord;
      String word;
      long frequency;
      long lastUpdated;
  }
  ```

**Operations Complexity**:
- Insert: O(L) where L = word length
- Search: O(L)
- Get Suggestions: O(L + N*log(K)) where N = total matches, K = top K
- Delete: O(L)

**Memory Estimate**:
- 1M words × 10 chars avg = ~10M nodes
- Each node ~100 bytes = ~1GB RAM
- With sharding: ~40MB per shard

### 2. Caching Layer

#### L1 Cache (Caffeine)

**Configuration**:
```yaml
Max Size: 10,000 entries
Write TTL: 30 minutes
Access TTL: 15 minutes
Eviction: LRU
```

**Benefits**:
- Ultra-low latency (microseconds)
- No network overhead
- Reduces load on Redis

**Trade-offs**:
- Per-instance (not shared)
- Limited size
- Memory overhead

#### L2 Cache (Redis)

**Configuration**:
```yaml
TTL: 1 hour
Serialization: JSON
Connection Pool: 50 max, 20 idle
```

**Key Structure**:
```
typeahead:shard:{a-z,#}:{query}:{limit}
```

**Benefits**:
- Shared across instances
- Larger capacity
- Persistence options

### 3. Data Storage

#### MongoDB Schema

**Collection: search_queries**
```javascript
{
  _id: ObjectId,
  query: String (indexed),
  frequency: Long,
  searchDate: DateTime (indexed),
  userId: String,
  sessionId: String,
  region: String,
  createdAt: DateTime,
  updatedAt: DateTime
}
```

**Indexes**:
- `query` + `searchDate` (compound)
- `searchDate` (for range queries)

**Sharding Strategy**:
- Shard key: `{query: 1, searchDate: 1}`
- Enables efficient queries and updates

### 4. Message Queue (Kafka)

**Topics**:

1. **search-queries**
   - Producer: Application instances
   - Consumer: DataUpdateService
   - Partition: 10 (for parallelism)
   - Retention: 7 days

2. **search-updates**
   - Producer: Admin API
   - Consumer: DataUpdateService
   - Partition: 3
   - Retention: 7 days

**Consumer Groups**:
- `typeahead-group`: Main consumer group
- Concurrency: 3 threads

## Scalability Design

### Horizontal Scaling

**Application Tier**:
- Stateless instances
- Auto-scaling based on CPU/Memory
- Load balancing (round-robin)

**Calculation**:
```
Peak Traffic: 115K req/sec
Per-instance: 60K req/sec (with caching)
Required: 2-3 instances (with headroom)
```

### Vertical Scaling

**Per Instance**:
- 4 CPU cores
- 8GB RAM (4GB for Trie, 2GB for L1 cache, 2GB for app)
- 50GB disk (logs, temp)

### Database Scaling

**MongoDB**:
- Replica Set: 1 Primary + 2 Secondaries
- Read Preference: Secondary (for analytics)
- Write Concern: Majority

**Sharding** (if needed):
- Shard by query prefix
- 3-5 shards for 100M+ records

### Cache Scaling

**Redis**:
- Master-Replica setup
- Sentinel for HA
- Cluster mode for > 10GB data

### Data Volume Estimates

**Daily**:
- Queries: 2B
- Unique queries: ~100M (5% unique)
- Storage: ~10GB/day
- 30-day retention: ~300GB

**Trie Size**:
- Total unique terms: 10M
- Memory: ~1GB per instance

## Fault Tolerance

### 1. Circuit Breaker

**Configuration**:
```yaml
Failure Threshold: 50%
Wait in Open: 60 seconds
Sliding Window: 100 calls
Min Calls: 10
```

**Behavior**:
- Open → Return fallback (empty results)
- Half-Open → Test with limited requests
- Closed → Normal operation

### 2. Rate Limiting

**Per User**:
- Limit: 100 requests/second
- Timeout: 500ms
- Response: 429 Too Many Requests

**Benefits**:
- Prevents abuse
- Fair resource allocation
- DoS protection

### 3. Retries

**Kafka Producer**:
- Retries: 3
- Backoff: 1 second
- Idempotence: Enabled

**Database Operations**:
- Connection pool recovery
- Automatic reconnection
- Query timeout: 5 seconds

### 4. Graceful Degradation

**Fallback Strategy**:
1. L1 Cache → L2 Cache → Trie → Empty Result
2. MongoDB down → Continue with Trie (read-only)
3. Redis down → Bypass L2, use L1 + Trie
4. Kafka down → Log locally, batch later

## Performance Optimization

### 1. Caching Strategy

**Cache Warming**:
- Pre-populate hot keys on startup
- Periodic refresh of popular queries

**Cache Invalidation**:
- Selective invalidation (by prefix)
- Lazy eviction
- TTL-based expiration

### 2. Query Optimization

**MongoDB**:
- Indexes on query + date
- Projection (fetch only needed fields)
- Aggregation pipeline for efficiency

**Trie Operations**:
- Early termination
- Limit results during traversal
- Reuse sorted heaps

### 3. Batch Processing

**Daily Updates**:
- Process in chunks (1000 queries)
- Parallel processing per shard
- Off-peak hours (2 AM)

### 4. Memory Management

**JVM Settings**:
```
-Xms4G -Xmx8G
-XX:+UseG1GC
-XX:MaxGCPauseMillis=200
```

**GC Tuning**:
- G1GC for low latency
- Young generation sizing
- GC logging enabled

## Security Considerations

### 1. API Security

**Authentication** (To be implemented):
- OAuth 2.0 / JWT
- API keys for admin endpoints
- Rate limiting per user/API key

**Authorization**:
- Role-based access control
- Admin endpoints restricted
- Audit logging

### 2. Data Protection

**Encryption**:
- TLS/SSL for all connections
- At-rest encryption (MongoDB, Redis)
- Secrets management (AWS Secrets Manager)

**PII Handling**:
- Anonymize user IDs
- GDPR compliance
- Data retention policies

### 3. Input Validation

**Query Sanitization**:
- Max length: 100 characters
- Allowed characters: alphanumeric + space
- SQL/NoSQL injection prevention

### 4. Network Security

**Firewall Rules**:
- Whitelist application IPs
- Restrict MongoDB/Redis/Kafka access
- VPC isolation (in cloud)

## Monitoring & Alerting

### Key Metrics

**Application**:
- Request rate, latency (P50, P95, P99)
- Error rate, success rate
- Cache hit rate
- Trie word count

**Infrastructure**:
- CPU, Memory, Disk usage
- Network I/O
- Database connections
- Kafka lag

### Alerts

**Critical**:
- Error rate > 5%
- P99 latency > 500ms
- Cache hit rate < 50%
- MongoDB connection failures

**Warning**:
- CPU > 80%
- Memory > 85%
- Disk > 80%
- Kafka lag > 10K messages

## Disaster Recovery

### Backup Strategy

**MongoDB**:
- Daily snapshots
- 30-day retention
- Point-in-time recovery

**Redis**:
- AOF persistence
- RDB snapshots every 1 hour
- Replica for HA

**Trie Data**:
- Rebuild from MongoDB
- Estimated rebuild time: 5-10 minutes

### Recovery Procedures

**Instance Failure**:
1. Auto-scaling replaces instance
2. New instance loads from cache/DB
3. Recovery time: < 5 minutes

**Database Failure**:
1. Failover to replica
2. Promote secondary to primary
3. Recovery time: < 1 minute

**Complete Outage**:
1. Restore from backups
2. Rebuild Trie from MongoDB
3. Warm up caches
4. Recovery time: < 30 minutes

## Future Enhancements

1. **Machine Learning**:
   - Personalized suggestions
   - Context-aware ranking
   - Trending queries

2. **Geographic Distribution**:
   - Multi-region deployment
   - Regional suggestions
   - Edge caching (CDN)

3. **Advanced Features**:
   - Fuzzy matching
   - Spell correction
   - Multi-language support

4. **Analytics**:
   - Real-time dashboards
   - A/B testing framework
   - User behavior analysis

---

This architecture is designed to be **scalable**, **resilient**, and **performant** while meeting the requirements of handling 100M daily active users with low latency.
