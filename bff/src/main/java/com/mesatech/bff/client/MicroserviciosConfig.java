package com.mesatech.bff.client;

import com.mesatech.bff.config.MesatechProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class MicroserviciosConfig {

    @Bean
    RestClient solicitudesRestClient(RestClient.Builder builder, MesatechProperties props) {
        return builder.clone().requestFactory(factory()).baseUrl(props.services().solicitudesUrl()).build();
    }

    @Bean
    RestClient catalogoRestClient(RestClient.Builder builder, MesatechProperties props) {
        return builder.clone().requestFactory(factory()).baseUrl(props.services().catalogoUrl()).build();
    }

    /** Cliente HTTP del JDK: soporta PATCH (HttpURLConnection no). */
    private static JdkClientHttpRequestFactory factory() {
        HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory f = new JdkClientHttpRequestFactory(client);
        f.setReadTimeout(Duration.ofSeconds(10));
        return f;
    }
}
