===============================================================================
  MESATECH CLOUD - EP3
  EXPERIMENTO DE CONSUMER LAG   (15 puntos de la pauta)
===============================================================================

QUE HAY QUE DEMOSTRAR
-------------------------------------------------------------------------------
  1. Lag por grupo y por particion en TRES momentos: antes del lote, con
     eventos pendientes, y despues de la recuperacion.
  2. El lag se calcula como LOG-END-OFFSET menos CURRENT-OFFSET, y el total
     del grupo es la suma de sus tres particiones.
  3. Comparar concurrencia 1 contra 3 con lotes equivalentes y la misma
     distribucion de keys.
  4. Informar volumen, asignaciones, tiempo de recuperacion y tasa de lectura.

  Los otros dos topicos siguen funcionando durante todo el incidente: solo se
  pausa el consumidor de solicitudes.creadas.


PREPARACION
-------------------------------------------------------------------------------
  Abre DOS ventanas de EC2 Instance Connect:

     Ventana A  ->  mesatech-ec2-kafka         (mide el lag)
     Ventana B  ->  mesatech-ec2-solicitudes   (pausa, carga y reanuda)

  En la ventana A, una sola vez:

     cd ~/mesatech-cloud/infra/kafka 2>/dev/null || { cd ~; git clone -q https://github.com/MatiasT1997/mesatech-cloud.git; cd mesatech-cloud/infra/kafka; }
     chmod +x medir-lag.sh


===============================================================================
  RONDA 1 - CONCURRENCIA 1
===============================================================================

 PASO 1  (ventana A)   medicion inicial
     ./medir-lag.sh "ronda1-concurrencia1-antes-del-lote"
     >>> CAPTURA

 PASO 2  (ventana B)   pausar el consumo, sin detener la aplicacion
     curl -s -X POST http://127.0.0.1:8081/internal/operacion/consumo/creadas/pausar; echo

     La API sigue aceptando solicitudes: eso es lo que hace que el lag crezca.

 PASO 3  (ventana B)   lote de 300 solicitudes
     date -u +%H:%M:%S
     curl -s -X POST "http://127.0.0.1:8081/internal/operacion/lote?n=300&categoriaId=5&prioridadId=3"; echo
     >>> CAPTURA  (anota los milisegundos que devuelve)

 PASO 4  (ventana A)   lag con eventos pendientes
     ./medir-lag.sh "ronda1-concurrencia1-con-pendientes"
     >>> CAPTURA   Aqui se ve el lag repartido en las TRES particiones.

 PASO 5  (ventana B)   reanudar y cronometrar
     date -u +%H:%M:%S.%3N
     curl -s -X POST http://127.0.0.1:8081/internal/operacion/consumo/creadas/reanudar; echo

 PASO 6  (ventana B)   esperar a que termine y medir la recuperacion
     sleep 60
     sudo grep '"grupo":"ms-solicitudes-creadas"' /var/log/mesatech/operacion.jsonl | tail -1
     >>> CAPTURA   La marca ts de esa linea menos la hora del paso 5 es el
                   TIEMPO DE RECUPERACION.

 PASO 7  (ventana A)   lag final
     ./medir-lag.sh "ronda1-concurrencia1-recuperado"
     >>> CAPTURA   El lag debe estar en 0.


===============================================================================
  RONDA 2 - CONCURRENCIA 3
===============================================================================

 PASO 8  (ventana B)   subir la concurrencia y reiniciar
     sudo sed -i 's/^KAFKA_CONCURRENCIA=.*/KAFKA_CONCURRENCIA=3/' /etc/mesatech/ms-solicitudes.env
     sudo systemctl restart mesatech-ms-solicitudes
     sleep 45
     curl -s http://127.0.0.1:8081/internal/operacion/consumo; echo
     >>> CAPTURA   Debe mostrar tres consumidores del grupo.

 PASO 9  (ventana A)   asignacion real de particiones
     sudo docker exec kafka kafka-consumer-groups --bootstrap-server localhost:29092 \
          --describe --group ms-solicitudes-creadas --members --verbose
     >>> CAPTURA   ESTA ES LA EVIDENCIA DE "asignaciones verificadas":
                   tres miembros, una particion cada uno.

 PASO 10  Repetir los pasos 1 a 7 con las etiquetas cambiadas a
          "ronda2-concurrencia3-...", con el MISMO lote de 300 y la misma
          categoria y prioridad, para que la distribucion de keys sea igual.

 PASO 11  (ventana B)   dejarlo como estaba
     sudo sed -i 's/^KAFKA_CONCURRENCIA=.*/KAFKA_CONCURRENCIA=1/' /etc/mesatech/ms-solicitudes.env
     sudo systemctl restart mesatech-ms-solicitudes


===============================================================================
  QUE ANOTAR PARA EL INFORME
===============================================================================

                                  Concurrencia 1      Concurrencia 3
  Eventos del lote                      300                 300
  Lag maximo total                      ___                 ___
  Lag por particion (0/1/2)          __/__/__            __/__/__
  Miembros del grupo                     1                   3
  Particiones por miembro                3                   1
  Tiempo de recuperacion (s)            ___                 ___
  Tasa de lectura (ev/s)                ___                 ___

  La tasa es 300 dividido por el tiempo de recuperacion.

  INTERPRETACION QUE HAY QUE ESCRIBIR:
  Con un solo consumidor, las tres particiones las atiende el mismo hilo y se
  procesan en serie. Con tres, cada uno toma una particion y avanzan en
  paralelo. El limite es el numero de particiones: un cuarto consumidor del
  mismo grupo quedaria sin asignacion y no aportaria nada.

  QUE REVISARIA UN OPERADOR SI EL LAG DE UNA PARTICION SIGUE ALTO:
  - Si solo una particion acumula, es una key caliente: demasiados eventos de
    la misma entidad. El reparto depende de hash(key).
  - Si el consumidor de esa particion esta vivo pero no avanza, hay que mirar
    operacion.jsonl: rechazos repetidos o un mensaje que falla siempre.
  - Contrastar con el RDS: si hay lag pero las filas siguen apareciendo, el
    consumidor avanza y el problema es de ritmo, no de bloqueo.

===============================================================================
