## This repo mimicks the flash-sale, where we have limited inventory(100 IPHONE-15) and 10K users hitting the /buy api at the same time. Redis based lock is used to assign the resource to exactly 100 people.

### Setups (all these needs to run in same docker network so as to identify each other)
- Mysql (orders and users table)
- REDIS (stores items count)
- NGINX (load balances between order-service instances)
- ORDER-SERVICE (exposes /buy api)

---

### Create docker network (needed as containers will identify each other within same network)
https://bhavyansh001.medium.com/docker-networking-explained-after-3-days-of-pulling-my-hair-out-7b91fa623802
https://labex.io/questions/what-are-the-benefits-of-using-docker-network-16256

New network
- docker network create flash-sale-net
- docker ps - list all running containers (assume mysql-server is already running)

Add containers in that network
- docker network connect flash-sale-net mysql-server

---

### DB data setup (mysql-docker.txt)
Start mysql in docker on same network or attach existing running container within that network
Following are the DB schema
Users - (create this manually)
+-------+--------------+------+-----+---------+----------------+
| Field | Type         | Null | Key | Default | Extra          |
+-------+--------------+------+-----+---------+----------------+
| id    | bigint       | NO   | PRI | NULL    | auto_increment |
| email | varchar(255) | YES  |     | NULL    |                |
+-------+--------------+------+-----+---------+----------------+
```sql
CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255),
    PRIMARY KEY (id)
);
```
We can run below script for adding 10k users
```sql
> SET SESSION cte_max_recursion_depth = 10000;

> INSERT INTO users (email)
    WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 10000
)
SELECT CONCAT('user', n, '@example.com')
FROM seq;
```

Orders - (this will be created automatically by order entity)
+------------+--------------+------+-----+---------+----------------+
| Field      | Type         | Null | Key | Default | Extra          |
+------------+--------------+------+-----+---------+----------------+
| id         | bigint       | NO   | PRI | NULL    | auto_increment |
| created_at | datetime(6)  | YES  |     | NULL    |                |
| product_id | varchar(255) | YES  |     | NULL    |                |
| status     | varchar(255) | YES  |     | NULL    |                |
| user_id    | bigint       | YES  |     | NULL    |                |
+------------+--------------+------+-----+---------+----------------+

---

### Redis data setup
Start redis in same docker network, use below command

```
docker run -d \
  --name flash-sale-redis \
  --network flash-sale-net \
  -p 6379:6379 \
  -v redis-data:/data \
  redis:7 \
  redis-server --appendonly yes
```

Enter redis container and add k-v

```
~ % docker exec -it flash-sale-redis redis-cli
127.0.0.1:6379> set inventory:IPHONE_15 100
OK
127.0.0.1:6379> get inventory:IPHONE_15
"100"
127.0.0.1:6379> exit
```

---

### Starting remaining components (SPBT Application, NGINX, k6(load testing))
Start order service, this is a script which mimicks real life rolling deployments (https://www.techtarget.com/searchitoperations/definition/rolling-deployment)
Leave changes as it or configure these fields in rolling-restart-order-service.sh :

IMAGE_NAME=order-service-app
NETWORK_NAME=flash-sale-net
SERVICE_PREFIX=order-service
HEALTH_ENDPOINT=/api/v1/orders/health
CONTAINER_PORT=8080
DB_PASSWORD=`<mysql-db-password>`

Run script to create 2 containers, if you want more container, make changes in nginx.conf file as well
- ./rolling-restart-order-service.sh

Start NGINX

```
docker run -d \
  --name flash-sale-nginx \
  --network flash-sale-net \
  -p 9090:80 \
  -v $(pwd)/nginx.conf:/etc/nginx/nginx.conf:ro \
  nginx:latest
```

Start load testing
- ./run-k6.sh

### Check springboot docker container logs, mysql orders table, redis inventory count
redis monitoring : docker exec -it flash-sale-redis redis-cli MONITOR