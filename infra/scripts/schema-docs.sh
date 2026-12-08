#!/usr/bin/env bash
# 빈 MySQL 에 Flyway 마이그레이션을 적용하고 tbls 로 docs/schema 를 다시 만든다. 설정은 루트 .tbls.yml.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
net=piki-schema-docs-$$
db=$net-mysql

cleanup() {
  docker rm -f "$db" >/dev/null 2>&1 || true
  docker network rm "$net" >/dev/null 2>&1 || true
}
trap cleanup EXIT

docker network create "$net" >/dev/null
# tbls 가 서버 버전을 schema.json 에 적어서 패치까지 고정해야 로컬과 CI 결과가 같다.
docker run -d --name "$db" --network "$net" \
  -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=piki \
  mysql:8.4.13 >/dev/null

# 초기화 중엔 임시 서버가 TCP 없이 떠서 소켓 ping 은 너무 일찍 성공한다. TCP 접속으로 기다린다.
for _ in $(seq 1 90); do
  docker exec "$db" mysql -h127.0.0.1 -uroot -proot -e 'SELECT 1' >/dev/null 2>&1 && break
  sleep 1
done

# placeholder 는 운영 데이터 backfill 용이라 빈 DB 의 스키마와 무관하다.
docker run --rm --network "$net" \
  -v "$root/src/main/resources/db/migration:/flyway/sql:ro" \
  flyway/flyway:12 \
  -url="jdbc:mysql://$db:3306/piki?allowPublicKeyRetrieval=true&useSSL=false" \
  -user=root -password=root \
  -locations=filesystem:/flyway/sql \
  -placeholders.s3publicbaseurl= \
  -outOfOrder=true \
  -q migrate

docker run --rm --network "$net" \
  --user "$(id -u):$(id -g)" \
  -v "$root:/work" -w /work \
  -e TBLS_DSN="mysql://root:root@$db:3306/piki" \
  ghcr.io/k1low/tbls:v1.97.0 doc --config .tbls.yml --rm-dist
