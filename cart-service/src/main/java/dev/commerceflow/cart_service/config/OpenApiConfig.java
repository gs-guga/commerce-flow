
package dev.commerceflow.cart_service.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Enter your CommerceFlow JWT access token."
)
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI cartServiceOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("CommerceFlow - Cart Service API")
                        .version("1.0.0")
                        .description("""
                                API responsável pelo gerenciamento dos
                                carrinhos de compras dos usuários.

                                Permite criar carrinhos, consultar itens,
                                alterar quantidades, remover produtos e
                                consultar carrinhos concluídos.

                                A autenticação utiliza JWT emitido pelo
                                Identity Service.
                                """))
                .addSecurityItem(
                        new SecurityRequirement()
                                .addList("bearerAuth")
                );
    }
}

