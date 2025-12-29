#!/bin/bash

set -e

SCRIPT_NAME=flash-sale-buy-test.js
K6_IMAGE=grafana/k6

echo "===================================="
echo "Starting k6 load test"
echo "Script: $SCRIPT_NAME"
echo "===================================="

docker run --rm \
  -v "$PWD:/scripts" \
  $K6_IMAGE run /scripts/$SCRIPT_NAME

echo "===================================="
echo "k6 test completed"
echo "===================================="
