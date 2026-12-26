package dev.villagelink.http;

import java.util.Map;
import java.util.Optional;

/** Consultas e ações da página. */
public interface Api {
    /**
     * Responde à consulta, ou devolve vazio quando nada mudou desde a última.
     *
     * @throws IllegalArgumentException quando a consulta é inválida
     */
    Optional<Reply> get(String path, Map<String, String> query) throws Exception;

    /**
     * Executa uma ação do jogador.
     *
     * @throws IllegalArgumentException quando a ação é inválida
     */
    void post(String path, String body) throws Exception;
}
