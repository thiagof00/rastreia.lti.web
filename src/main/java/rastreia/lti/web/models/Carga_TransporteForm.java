package rastreia.lti.web.models;

public class Carga_TransporteForm {
    private Carga carga = new Carga();
    private EtapaTransporte etapa = new EtapaTransporte();

    public Carga getCarga() {
        return carga;
    }

    public void setCarga(Carga carga) {
        this.carga = carga;
    }

    public EtapaTransporte getEtapa() {
        return etapa;
    }

    public void setEtapa(EtapaTransporte etapa) {
        this.etapa = etapa;
    }

}
