#!/usr/bin/env bash
# =============================================================================
#  MesaTech Cloud - EP3
#  Crea los 8 security groups, sus reglas y las 6 EC2 de una sola vez.
#
#  COMO USARLO:
#    1. Abre la consola de AWS y haz clic en el icono >_ (CloudShell), arriba.
#    2. Escribe:   nano infra.sh      y pega TODO este archivo.
#    3. Rellena MI_IP mas abajo con tu IP publica (la de tu casa).
#    4. Ctrl+O, Enter, Ctrl+X
#    5. bash infra.sh
#
#  Es idempotente: si lo vuelves a correr, no duplica nada.
#  No crea las RDS: esas las dejamos en la consola porque conviene ver
#  las opciones de respaldo y acceso publico con calma.
# =============================================================================
set -euo pipefail

# ---------------------------------------------------------------- parametros
REGION="us-east-1"
KEY_NAME="vockey"          # el par de claves del Learner Lab. Cambialo si usas otro.
MI_IP=""                   # <<< RELLENA: tu IP publica. Ej: "190.44.12.33"
                           #     La sacas en https://checkip.amazonaws.com

INSTANCE_CONNECT="18.206.107.24/29"   # rango de EC2 Instance Connect en us-east-1

if [ -z "$MI_IP" ]; then
  echo "ERROR: rellena MI_IP arriba con tu IP publica antes de ejecutar."
  echo "       Abre https://checkip.amazonaws.com en tu navegador."
  exit 1
fi
MI_IP_CIDR="${MI_IP}/32"

export AWS_DEFAULT_REGION="$REGION"

echo "==============================================================="
echo "  MesaTech EP3 - construccion de infraestructura"
echo "==============================================================="

VPC=$(aws ec2 describe-vpcs --filters Name=isDefault,Values=true \
        --query 'Vpcs[0].VpcId' --output text)
SUBNET=$(aws ec2 describe-subnets --filters Name=vpc-id,Values="$VPC" \
        --query 'Subnets[0].SubnetId' --output text)
AMI=$(aws ssm get-parameters \
        --names /aws/service/canonical/ubuntu/server/24.04/stable/current/amd64/hvm/ebs-gp3/ami-id \
        --query 'Parameters[0].Value' --output text)

echo "  VPC    : $VPC"
echo "  Subnet : $SUBNET"
echo "  AMI    : $AMI  (Ubuntu 24.04 LTS)"
echo "  Tu IP  : $MI_IP_CIDR"
echo

# ------------------------------------------------------------ security groups
crear_sg () {
  local nombre="$1" desc="$2" id
  id=$(aws ec2 describe-security-groups \
        --filters Name=group-name,Values="$nombre" Name=vpc-id,Values="$VPC" \
        --query 'SecurityGroups[0].GroupId' --output text 2>/dev/null || echo "None")
  if [ "$id" = "None" ] || [ -z "$id" ]; then
    id=$(aws ec2 create-security-group --group-name "$nombre" \
          --description "$desc" --vpc-id "$VPC" --query GroupId --output text)
    echo "  creado   $nombre  ($id)" >&2
  else
    echo "  existe   $nombre  ($id)" >&2
  fi
  echo "$id"
}

echo "--- Security groups ---"
SG_REACT=$(crear_sg mesatech-react-sg            "Frontend React servido por nginx")
SG_BFF=$(crear_sg mesatech-bff-sg                "BFF Spring Boot detras de API Gateway")
SG_CAT=$(crear_sg mesatech-catalogo-sg           "Microservicio de catalogo, publicador")
SG_SOL=$(crear_sg mesatech-solicitudes-sg        "Microservicio de solicitudes, consumidor")
SG_RABBIT=$(crear_sg mesatech-rabbitmq-sg        "Broker RabbitMQ en Docker")
SG_KAFKA=$(crear_sg mesatech-kafka-sg            "Broker Apache Kafka y Kafka UI")
SG_RDSCAT=$(crear_sg mesatech-rds-catalogo-sg    "RDS PostgreSQL de catalogo")
SG_RDSSOL=$(crear_sg mesatech-rds-solicitudes-sg "RDS PostgreSQL de solicitudes")
echo

# Una regla puede existir ya: en ese caso AWS devuelve Duplicate y seguimos.
regla_cidr () {  # sg puerto cidr descripcion
  aws ec2 authorize-security-group-ingress --group-id "$1" --ip-permissions \
    "IpProtocol=tcp,FromPort=$2,ToPort=$2,IpRanges=[{CidrIp=$3,Description=\"$4\"}]" \
    >/dev/null 2>&1 && echo "    + $1 tcp/$2 desde $3" || echo "    = $1 tcp/$2 desde $3 (ya existia)"
}

regla_sg () {    # sg puerto sg_origen descripcion
  aws ec2 authorize-security-group-ingress --group-id "$1" --ip-permissions \
    "IpProtocol=tcp,FromPort=$2,ToPort=$2,UserIdGroupPairs=[{GroupId=$3,Description=\"$4\"}]" \
    >/dev/null 2>&1 && echo "    + $1 tcp/$2 desde grupo $3" || echo "    = $1 tcp/$2 desde grupo $3 (ya existia)"
}

echo "--- Reglas ---"
echo "  react"
regla_cidr "$SG_REACT"  443 "0.0.0.0/0"          "HTTPS del frontend"
regla_cidr "$SG_REACT"   80 "0.0.0.0/0"          "Redireccion a HTTPS"
regla_cidr "$SG_REACT"   22 "$INSTANCE_CONNECT"  "EC2 Instance Connect"

echo "  bff"
regla_cidr "$SG_BFF"   8080 "0.0.0.0/0"          "API Gateway no publica rango fijo"
regla_cidr "$SG_BFF"     22 "$INSTANCE_CONNECT"  "EC2 Instance Connect"

echo "  catalogo"
regla_sg   "$SG_CAT"   8082 "$SG_BFF"            "Solo el BFF consume esta API interna"
regla_cidr "$SG_CAT"     22 "$INSTANCE_CONNECT"  "EC2 Instance Connect"

echo "  solicitudes"
regla_sg   "$SG_SOL"   8081 "$SG_BFF"            "Solo el BFF consume esta API interna"
regla_cidr "$SG_SOL"     22 "$INSTANCE_CONNECT"  "EC2 Instance Connect"

echo "  rabbitmq"
regla_sg   "$SG_RABBIT" 5672 "$SG_CAT"           "AMQP del publicador"
regla_sg   "$SG_RABBIT" 5672 "$SG_SOL"           "AMQP del consumidor"
regla_cidr "$SG_RABBIT" 15672 "$MI_IP_CIDR"      "Panel de administracion"
regla_cidr "$SG_RABBIT"    22 "$INSTANCE_CONNECT" "EC2 Instance Connect"

echo "  kafka"
regla_sg   "$SG_KAFKA"  9092 "$SG_CAT"           "Productor y consumidor de catalogo"
regla_sg   "$SG_KAFKA"  9092 "$SG_SOL"           "Productor y consumidor de solicitudes"
regla_cidr "$SG_KAFKA"  8080 "$MI_IP_CIDR"       "Kafka UI"
regla_cidr "$SG_KAFKA"    22 "$INSTANCE_CONNECT" "EC2 Instance Connect"

echo "  rds"
regla_sg   "$SG_RDSCAT" 5432 "$SG_CAT"           "Solo su microservicio propietario"
regla_sg   "$SG_RDSSOL" 5432 "$SG_SOL"           "Solo su microservicio propietario"
echo

# ------------------------------------------------------------------- las EC2
lanzar () {   # nombre tipo sg
  local nombre="$1" tipo="$2" sg="$3" id
  id=$(aws ec2 describe-instances \
        --filters Name=tag:Name,Values="$nombre" "Name=instance-state-name,Values=pending,running,stopped" \
        --query 'Reservations[0].Instances[0].InstanceId' --output text 2>/dev/null || echo "None")
  if [ "$id" != "None" ] && [ -n "$id" ]; then
    echo "  existe   $nombre  ($id)"
    return
  fi
  id=$(aws ec2 run-instances \
        --image-id "$AMI" --instance-type "$tipo" \
        --key-name "$KEY_NAME" --security-group-ids "$sg" --subnet-id "$SUBNET" \
        --associate-public-ip-address \
        --block-device-mappings 'DeviceName=/dev/sda1,Ebs={VolumeSize=16,VolumeType=gp3}' \
        --tag-specifications "ResourceType=instance,Tags=[{Key=Name,Value=$nombre},{Key=Proyecto,Value=MesaTechEP3}]" \
        --query 'Instances[0].InstanceId' --output text)
  echo "  lanzada  $nombre  ($id)  $tipo"
}

echo "--- Instancias EC2 ---"
lanzar mesatech-ec2-react        t3.small  "$SG_REACT"
lanzar mesatech-ec2-bff          t3.small  "$SG_BFF"
lanzar mesatech-ec2-catalogo     t3.small  "$SG_CAT"
lanzar mesatech-ec2-solicitudes  t3.small  "$SG_SOL"
lanzar mesatech-ec2-rabbitmq     t3.small  "$SG_RABBIT"
lanzar mesatech-ec2-kafka        t3.medium "$SG_KAFKA"
echo

echo "Esperando a que arranquen (puede tardar un minuto)..."
sleep 45

echo
echo "==============================================================="
echo "  RESULTADO  -  copia esta tabla al bloc de notas"
echo "==============================================================="
aws ec2 describe-instances \
  --filters Name=tag:Proyecto,Values=MesaTechEP3 "Name=instance-state-name,Values=pending,running" \
  --query 'Reservations[].Instances[].{Nombre:Tags[?Key==`Name`]|[0].Value,Tipo:InstanceType,Privada:PrivateIpAddress,Publica:PublicIpAddress,Estado:State.Name}' \
  --output table

echo
echo "Grupos de seguridad de las RDS (asocialos al crearlas):"
echo "   RDS Catalogo    : $SG_RDSCAT"
echo "   RDS Solicitudes : $SG_RDSSOL"
echo
echo "Listo. Siguiente: crear las dos RDS en la consola y asociarles esos grupos."
