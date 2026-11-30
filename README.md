# microservicios-ordenes

[![CI](https://github.com/Whiteherobot/microservicios-ordenes/actions/workflows/ci.yml/badge.svg)](https://github.com/Whiteherobot/microservicios-ordenes/actions/workflows/ci.yml)

Sistema de órdenes de compra repartido en tres microservicios en lenguajes
distintos, detrás de un API Gateway. Proyecto de Sistemas Distribuidos (enero de
2026).

![Frontend: catálogo, alta de productos y creación de órdenes](docs/frontend.png)

```
navegador ──> api-gateway (nginx :8080) ──┬──> product-service  (Spring Boot)  ──> PostgreSQL
              sirve el frontend           ├──> order-service    (Quarkus)      ──> MySQL
                                          └──> shipping-service (FastAPI)
              order-service llama a product-service y shipping-service
```

| Servicio | Qué hace |
|---|---|
| product-service | Catálogo con precio, stock y peso por unidad. Descuenta stock con un `UPDATE` condicional, así dos órdenes a la vez no lo dejan negativo. |
| shipping-service | Costo de envío: 5 USD + 0,50 por kg + 0,20 por km. |
| order-service | Crea la orden: busca el producto, calcula el envío con el peso del producto por la cantidad, descuenta stock y guarda. Si no puede guardar, devuelve el stock. |
| api-gateway | Único puerto expuesto; enruta `/v1/products` y `/v1/orders` y sirve el frontend. |

Tolerancia a fallos en order-service (MicroProfile Fault Tolerance): timeouts,
reintentos y circuit breaker en las llamadas a los otros servicios. Descontar
stock no se reintenta, porque no es idempotente. Si un servicio no responde, la
orden devuelve 503 sin tocar el stock. Con la cabecera `Idempotency-Key`,
repetir la misma petición devuelve la orden ya creada en lugar de crear otra.

## Levantar

```bash
docker compose up --build
```

La primera vez tarda unos minutos (compila los dos servicios Java). El frontend
queda en http://localhost:8080 (`PUERTO=8580 docker compose up --build` si el
puerto está ocupado).

```bash
curl -X POST localhost:8080/v1/products -H 'Content-Type: application/json' \
  -d '{"name": "Monitor 24", "price": 150, "stock": 5, "weight": 4.5}'

curl -X POST localhost:8080/v1/orders -H 'Content-Type: application/json' -H 'Idempotency-Key: compra-1' \
  -d '{"productId": 1, "quantity": 2, "destination": "Cuenca", "distance": 12}'
# {"id":1,"productId":1,"quantity":2,"destination":"Cuenca","subtotal":300.0,"shippingCost":11.9,"total":311.9,"status":"CONFIRMED"}
```

Errores: 400 si faltan datos, 404 si el producto no existe, 409 si no alcanza el
stock y 503 si un servicio no responde. La documentación OpenAPI de
order-service está en `/q/openapi` dentro del contenedor.

## Pruebas

```bash
cd product-service && ./mvnw test        # API, errores y 20 descuentos simultáneos (H2)
cd order-service && mvn test             # orquestación con H2 y servicios simulados
cd shipping-service && pytest            # tarifa y validaciones
scripts/probar.sh                        # con el compose levantado, todo por el gateway
```

La CI corre las pruebas de cada servicio y después levanta el compose y ejecuta
`scripts/probar.sh`, que incluye apagar shipping-service y comprobar el 503.

## Kubernetes

`k8s/microservicios.yaml` se generó del compose con Kompose para desplegarlo en
Minikube:

```bash
eval $(minikube docker-env)
docker build -f api-gateway/Dockerfile -t microservices-project/api-gateway:latest .
docker build -t microservices-project/product-service:latest product-service
docker build -t microservices-project/order-service:latest order-service
docker build -t microservices-project/shipping-service:latest shipping-service
kubectl create namespace microservices
kubectl apply -f k8s -n microservices
kubectl port-forward service/api-gateway 18080:8080 -n microservices
```

Los manifiestos no se prueban en la CI.

## De dónde sale

El proyecto ya tenía la arquitectura completa, pero varias piezas no hacían lo
que decían. Los `@Retry` y `@CircuitBreaker` de order-service estaban en métodos
llamados desde la misma clase, así que nunca actuaban; el `Idempotency-Key` solo
se escribía en el log; para devolver stock se descontaba una cantidad negativa,
algo que la API pública también aceptaba; descontar stock no era atómico; los
errores de product-service salían como 500, y los healthchecks del gateway y de
los servicios Java nunca daban sano. En 2026 se corrigió todo eso, se agregaron
pruebas en los tres servicios y una CI que levanta el sistema completo. También
se dejó de versionar `target/` y se reemplazaron las dos guías largas por este
README. El repo se llamaba `microservices-project`.

Licencia MIT.

## Licencia

MIT. Ver [LICENSE](LICENSE).
