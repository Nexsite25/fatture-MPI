package com.pmi.fatture.model;

public record AllegatoDdt(long id, long documentoId, String nomeFile, String tipoMime,
                          byte[] contenuto) {
}
