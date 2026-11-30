#!/bin/sh
# Cria no Kibana a visão "HealthSys - logs" (índices healthsys-logs-*), para os logs aparecerem já no Discover.
until curl -s http://kibana:5601/api/status | grep -q '"level":"available"'; do
  echo "Esperando o Kibana..."; sleep 5
done
curl -s -X POST http://kibana:5601/api/data_views/data_view \
  -H 'kbn-xsrf: true' -H 'Content-Type: application/json' \
  -d '{"data_view":{"id":"healthsys-logs","title":"healthsys-logs-*","name":"HealthSys - logs","timeFieldName":"@timestamp"},"override":true}'
echo
echo "Pronto: abra http://localhost:5601 > Discover > HealthSys - logs"
