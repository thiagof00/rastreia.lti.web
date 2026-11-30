package rastreia.lti.web.models.records;

public record NovaEtapaRequest(
        Long idCaminhao,
        Long idCarreta,
        Long idMotorista,
        String proximaParada,
        String observacoes) {
}