# Broker RabbitMQ — EP2 MesaTech Cloud

Instalacion desde cero en la **EC2 C** (Ubuntu 24.04 LTS). Ninguno de estos
recursos viene preconfigurado: todos se crean en esta maquina.

## 1. Docker Engine y plugin Compose

```bash
sudo apt update && sudo apt upgrade -y
cat /etc/os-release                      # dejar constancia de la version de Ubuntu

sudo apt install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc

echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] \
https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo $VERSION_CODENAME) stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker

docker --version            # anotar para el informe
docker compose version      # anotar para el informe
sudo usermod -aG docker $USER && newgrp docker
```

## 2. Levantar el broker

```bash
mkdir -p ~/mesatech-rabbitmq && cd ~/mesatech-rabbitmq
# copiar aqui compose.yaml y .env.example
cp .env.example .env
nano .env                              # poner las credenciales reales

docker compose config --quiet          # valida: sin salida significa OK
docker compose pull
docker compose up -d
docker compose ps
docker logs rabbitmq | tail -40
docker exec rabbitmq rabbitmq-diagnostics ping
docker exec rabbitmq rabbitmqctl version   # fijar esta version en compose.yaml
ss -lnt | grep -E '5672|15672'
```

Panel de administracion: `http://<IP_PUBLICA_EC2_C>:15672`

## 3. Recursos de mensajeria

Se crean desde el panel, con el usuario administrador del `.env`.

### Usuarios de aplicacion

Dos usuarios diferenciados, **sin** tag de administrador. Ninguna aplicacion
usa `guest` ni el usuario administrador.

| Usuario | Lo usa | Virtual host |
|---|---|---|
| `catalogo_publicador` | ms-catalogo en la EC2 A | `mesatech` |
| `solicitudes_consumidor` | ms-solicitudes en la EC2 B | `mesatech` |

Permisos de ambos sobre `mesatech`: Configure `.*`, Write `.*`, Read `.*`.

> En este laboratorio se usa `.*` por simplicidad. El minimo real seria:
> el publicador solo necesita **write** sobre el exchange, y el consumidor solo
> **read** sobre la cola. Conviene decirlo en la defensa.

### Exchange, cola y binding

| Recurso | Valor |
|---|---|
| Virtual host | `mesatech` |
| Exchange | `catalogo.exchange` — tipo `direct`, Durable, sin auto-delete, no interno |
| Cola | `solicitudes.catalogo.queue` — Classic, Durable, sin auto-delete |
| Binding | de `catalogo.exchange` a `solicitudes.catalogo.queue` con routing key `categoria.creada` |

Durable conserva la **definicion** tras reiniciar el broker. Para conservar los
**mensajes** se necesitan ademas dos cosas: que se publiquen como persistentes
(lo hace `CategoriaPublisher`) y que el volumen no se borre.

## 4. Puertos y origenes autorizados

| Destino | Puerto | Origen autorizado |
|---|---|---|
| EC2 C (AMQP) | 5672 | security groups de la EC2 A y de la EC2 B, por red privada |
| EC2 C (gestion) | 15672 | IP administrativa `/32` |
| EC2 C (SSH) | 22 | IP administrativa `/32` |

El mapeo de puertos del contenedor y las reglas del security group son
controles **distintos**: el primero expone el puerto en la EC2, el segundo
decide quien puede alcanzarlo.

## 5. Operacion

```bash
docker compose stop      # detener conservando datos (pruebas P5 y P7)
docker compose start
docker compose down      # elimina el contenedor, CONSERVA el volumen
docker compose up -d     # recrea el contenedor sobre el mismo volumen

docker volume ls | grep mesatech     # el volumen debe seguir existiendo
```

`docker compose down -v` **si** borra el volumen. No usarlo durante las pruebas.
