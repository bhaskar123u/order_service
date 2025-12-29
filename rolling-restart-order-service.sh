#!/bin/bash

set -e

IMAGE_NAME=order-service-app
NETWORK_NAME=flash-sale-net
SERVICE_PREFIX=order-service
HEALTH_ENDPOINT=/api/v1/orders/health
CONTAINER_PORT=8080
DB_PASSWORD='@GH72DBUW^@@&#NSsajzJI#$'

read -p "Enter desired number of order-service instances: " DESIRED_COUNT

if ! [[ "$DESIRED_COUNT" =~ ^[0-9]+$ ]] || [ "$DESIRED_COUNT" -le 0 ]; then
  echo "[ERROR] Invalid instance count"
  exit 1
fi

echo "========================================"
echo "Rolling restart: Order Service"
echo "Desired instances: $DESIRED_COUNT"
echo "========================================"

echo "[STEP 1] Building application JAR..."
mvn clean package -DskipTests
echo "[OK] JAR build completed"

echo "[STEP 2] Building Docker image..."
docker build -t $IMAGE_NAME .
echo "[OK] Docker image built"

echo "----------------------------------------"

for (( i=1; i<=DESIRED_COUNT; i++ )); do
  INSTANCE_NAME="$SERVICE_PREFIX-$i"
  echo "[INSTANCE] Handling $INSTANCE_NAME"

  if docker ps -a --format '{{.Names}}' | grep -w "$INSTANCE_NAME" >/dev/null; then
    echo "  -> $INSTANCE_NAME exists, stopping"
    docker stop "$INSTANCE_NAME" >/dev/null
    echo "  -> Removing $INSTANCE_NAME"
    docker rm "$INSTANCE_NAME" >/dev/null
  else
    echo "  -> $INSTANCE_NAME does not exist, creating new"
  fi

  echo "  -> Starting $INSTANCE_NAME"
  docker run -d \
    --name "$INSTANCE_NAME" \
    --network "$NETWORK_NAME" \
    -e SPRING_DATASOURCE_URL=jdbc:mysql://mysql-server:3306/flash_sale \
    -e SPRING_DATASOURCE_USERNAME=bsharan \
    -e SPRING_DATASOURCE_PASSWORD=$DB_PASSWORD \
    "$IMAGE_NAME" >/dev/null

  echo "  -> Waiting for application readiness..."

  HEALTHY=false

  for attempt in {1..10}; do
    HEALTH_RESPONSE=$(docker exec "$INSTANCE_NAME" \
      curl -s localhost:$CONTAINER_PORT$HEALTH_ENDPOINT || true)

    if [[ "$HEALTH_RESPONSE" == OK* ]]; then
      HEALTHY=true
      echo "  [HEALTHY] $INSTANCE_NAME responded: $HEALTH_RESPONSE (attempt $attempt)"
      break
    else
      echo "  -> Not healthy yet (attempt $attempt), retrying..."
      sleep 2
    fi
  done

  if [ "$HEALTHY" = false ]; then
    echo "  [UNHEALTHY] $INSTANCE_NAME failed health checks"
    echo "  Rolling restart aborted"
    exit 1
  fi

  echo "[DONE] $INSTANCE_NAME is ready"
  echo "----------------------------------------"
done

echo "========================================"
echo "Rolling restart completed successfully"
echo "========================================"

# touch <file-name>.sh
# chmod +x <file-name>.sh