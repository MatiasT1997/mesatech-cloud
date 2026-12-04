package com.mesatech.solicitudes.kafka;

import com.mesatech.solicitudes.service.eventos.EventosInternos.EstadoCambiado;
import com.mesatech.solicitudes.service.eventos.EventosInternos.SolicitudCreada;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publica en Kafka DESPUES de que la transaccion de base de datos confirmo.
 *
 * Es una decision consciente y conviene saber defenderla:
 *
 *  - Si se publicara dentro de la transaccion, un fallo del broker revertiria
 *    una escritura que el usuario ya vio como exitosa, y ademas se podria
 *    publicar un evento de algo que al final no quedo guardado.
 *  - Publicando despues del commit, el dato esta firme cuando se anuncia. El
 *    riesgo que queda es el inverso: guardado sin publicar. Eso se informa en
 *    el log operativo con resultado FALLO_ENVIO, no se oculta.
 *
 * Resolverlo del todo exige el patron outbox, que la evaluacion deja fuera de
 * alcance; la limitacion queda documentada igual que en la EP2.
 */
@Component
public class PublicadorTrasCommit {

    private static final Logger log = LoggerFactory.getLogger(PublicadorTrasCommit.class);

    private final SolicitudEventoProducer productor;

    public PublicadorTrasCommit(SolicitudEventoProducer productor) {
        this.productor = productor;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alCrearse(SolicitudCreada e) {
        try {
            productor.publicarCreada(e.solicitud());
        } catch (RuntimeException ex) {
            log.error("La solicitud {} quedo guardada en RDS pero su evento no se pudo publicar",
                      e.solicitud().getId(), ex);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alCambiarEstado(EstadoCambiado e) {
        try {
            productor.publicarCambioEstado(e.solicitud(), e.estadoAnterior(),
                                           e.comentario(), e.usuarioId());
        } catch (RuntimeException ex) {
            log.error("El cambio de estado de la solicitud {} quedo guardado pero su evento no se publico",
                      e.solicitud().getId(), ex);
        }
    }
}
