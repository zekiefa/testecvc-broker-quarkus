package br.com.cvc.broker.identity;

import java.util.Set;

/**
 * Cliente autenticado na requisição: id e escopos. A chave em claro não entra aqui.
 */
public record AuthenticatedClient(java.util.UUID id, Set<String> scopes) {
}
