package br.com.cvc.broker.identity;

import jakarta.enterprise.context.RequestScoped;

/**
 * Cliente autenticado no request corrente. O {@code ApiKeyFilter} preenche;
 * os recursos leem o id para não confiar em parâmetro de query.
 */
@RequestScoped
public class ApiClientContext {

    private AuthenticatedClient client;

    public void set(final AuthenticatedClient client) {
        this.client = client;
    }

    /** @throws IllegalStateException se lido sem autenticação (o filtro deveria ter barrado antes) */
    public AuthenticatedClient require() {
        if (this.client == null) {
            throw new IllegalStateException("request not authenticated");
        }
        return this.client;
    }
}
