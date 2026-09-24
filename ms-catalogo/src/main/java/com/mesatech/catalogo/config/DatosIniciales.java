package com.mesatech.catalogo.config;

import com.mesatech.catalogo.model.Categoria;
import com.mesatech.catalogo.model.Prioridad;
import com.mesatech.catalogo.repository.CategoriaRepository;
import com.mesatech.catalogo.repository.PrioridadRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Carga un catalogo base solo si las tablas estan vacias. */
@Configuration
public class DatosIniciales {

    @Bean
    CommandLineRunner cargarCatalogo(CategoriaRepository categorias, PrioridadRepository prioridades) {
        return args -> {
            if (categorias.count() == 0) {
                categorias.save(new Categoria("Hardware", "Equipos, impresoras y perifericos"));
                categorias.save(new Categoria("Software", "Instalacion y errores de aplicaciones"));
                categorias.save(new Categoria("Redes", "Conectividad, WiFi y VPN"));
                categorias.save(new Categoria("Cuentas y accesos", "Contrasenas, permisos y correo"));
            }
            if (prioridades.count() == 0) {
                prioridades.save(new Prioridad("Critica", 1, 4));
                prioridades.save(new Prioridad("Alta", 2, 8));
                prioridades.save(new Prioridad("Media", 3, 24));
                prioridades.save(new Prioridad("Baja", 4, 72));
            }
        };
    }
}
