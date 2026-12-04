package br.edu.ifpe.reservas.servico;

import br.edu.ifpe.reservas.excecao.ConflitoDeHorarioException;
import br.edu.ifpe.reservas.excecao.RegraDeReservaException;
import br.edu.ifpe.reservas.modelo.AreaDeCultivo;
import br.edu.ifpe.reservas.modelo.IntervaloLivre;
import br.edu.ifpe.reservas.modelo.Reserva;
import br.edu.ifpe.reservas.modelo.ResumoOcupacao;
import br.edu.ifpe.reservas.modelo.LinhaRelatorio;

import java.time.YearMonth;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

public class GerenciadorReservas {
    private final HashMap<String, AreaDeCultivo> areas = new HashMap<>();
    private final ArrayList<Reserva> reservas = new ArrayList<>();
    private int proximoNumero = 1;

    // ---------- Cadastro e reservas ----------

    public void cadastrarArea(AreaDeCultivo area) throws RegraDeReservaException {
        if (area == null) {
            throw new RegraDeReservaException("A área de cultivo não pode ser nula.");
        }
        if (areas.containsKey(area.getCodigo())) {
            throw new RegraDeReservaException("Já existe uma área com o código " + area.getCodigo() + ".");
        }
        areas.put(area.getCodigo(), area);
    }

    // Encontra uma área pelo código, pelo nome ou pelo tipo, sem diferenciar maiúsculas de minúsculas
    public AreaDeCultivo buscarArea(String texto) throws RegraDeReservaException {
        if (texto == null || texto.isBlank()) {
            throw new RegraDeReservaException("Informe a área (código, nome ou tipo).");
        }
        String procurado = texto.trim();

        // 1) Pelo código: o caminho direto, com o HashMap
        AreaDeCultivo porCodigo = areas.get(procurado.toUpperCase());
        if (porCodigo != null) {
            return porCodigo;
        }

        // 2) Pelo nome e 3) pelo tipo
        List<AreaDeCultivo> porNome = new ArrayList<>();
        List<AreaDeCultivo> porTipo = new ArrayList<>();
        for (AreaDeCultivo area : listarAreas()) {
            if (area.getNome().equalsIgnoreCase(procurado)) {
                porNome.add(area);
            }
            if (area.tipo().equalsIgnoreCase(procurado)) {
                porTipo.add(area);
            }
        }

        if (porNome.size() == 1) {
            return porNome.get(0);
        }
        if (porNome.size() > 1) {
            throw areaAmbigua(procurado, porNome);
        }
        if (porTipo.size() == 1) {
            return porTipo.get(0);
        }
        if (porTipo.size() > 1) {
            throw areaAmbigua(procurado, porTipo);
        }
        throw new RegraDeReservaException("Área de cultivo não encontrada: " + procurado);
    }

    // Quando mais de uma área combina com o que foi digitado, o programa não adivinha: pede o código
    private static RegraDeReservaException areaAmbigua(String procurado, List<AreaDeCultivo> encontradas) {
        List<String> codigos = new ArrayList<>();
        for (AreaDeCultivo area : encontradas) {
            codigos.add(area.getCodigo());
        }
        return new RegraDeReservaException("\"" + procurado + "\" corresponde a mais de uma área ("
                + String.join(", ", codigos) + "). Informe o código.");
    }

    // "hoje" vem de fora (só o App chama LocalDate.now()), para as regras serem testáveis
    public Reserva reservar(String referenciaArea, String solicitante, LocalDate data,
                            LocalTime inicio, LocalTime fim, String finalidade, LocalDate hoje)
            throws RegraDeReservaException, ConflitoDeHorarioException {

        AreaDeCultivo area = buscarArea(referenciaArea);

        // O construtor valida textos, data, horários e fim depois do início
        Reserva nova = new Reserva(proximoNumero, area, solicitante, data, inicio, fim, finalidade);

        // Data passada e antecedência mínima (a antecedência vem da subclasse: polimorfismo)
        if (data.isBefore(hoje)) {
            throw new RegraDeReservaException("Não é possível reservar uma data que já passou.");
        }
        long diasDeAntecedencia = ChronoUnit.DAYS.between(hoje, data);
        if (diasDeAntecedencia < area.antecedenciaMinimaDias()) {
            throw new RegraDeReservaException(area.tipo() + " exige antecedência mínima de "
                    + area.antecedenciaMinimaDias() + " dia(s).");
        }

        // RN6: duração máxima e horário de funcionamento (polimorfismo)
        if (nova.duracao().compareTo(area.duracaoMaxima()) > 0) {
            throw new RegraDeReservaException("A duração máxima para " + area.tipo()
                    + " é de " + area.duracaoMaxima().toMinutes() + " minutos.");
        }
        if (inicio.isBefore(area.abertura())) {
            throw new RegraDeReservaException(area.tipo() + " só abre às "
                    + Reserva.formatarHora(area.abertura()) + ".");
        }
        if (fim.isAfter(area.fechamento())) {
            throw new RegraDeReservaException(area.tipo() + " fecha às "
                    + Reserva.formatarHora(area.fechamento()) + ".");
        }

        // RN5: conflito com reservas já existentes
        for (Reserva existente : reservas) {
            if (existente.conflitaCom(nova)) {
                throw new ConflitoDeHorarioException("Conflito com a reserva #" + existente.getNumero()
                        + " (" + Reserva.formatarData(existente.getData()) + " "
                        + Reserva.formatarHora(existente.getInicio()) + "-"
                        + Reserva.formatarHora(existente.getFim()) + ").");
            }
        }

        reservas.add(nova);
        proximoNumero++;
        return nova;
    }

    public void cancelar(int numero) throws RegraDeReservaException {
        Reserva reserva = buscarReserva(numero);
        reservas.remove(reserva);
    }

    // ---------- Consultas (RN9) ----------

    // Método SOBRECARREGADO (RT6): mesmo nome, parâmetros diferentes.

    // Agenda de um dia, de todas as áreas
    public List<Reserva> agendaDoDia(LocalDate data) {
        List<Reserva> resultado = new ArrayList<>();
        for (Reserva r : reservas) {
            if (r.getData().equals(data)) {
                resultado.add(r);
            }
        }
        resultado.sort(Comparator.comparing(Reserva::getInicio));
        return resultado;
    }

    // Agenda de um dia, só de uma área (código, nome ou tipo)
    public List<Reserva> agendaDoDia(LocalDate data, String referenciaArea) throws RegraDeReservaException {
        AreaDeCultivo area = buscarArea(referenciaArea);
        List<Reserva> resultado = new ArrayList<>();
        for (Reserva r : agendaDoDia(data)) {
            if (r.getArea().getCodigo().equals(area.getCodigo())) {
                resultado.add(r);
            }
        }
        return resultado;
    }

    // B4: intervalos sem reserva de uma área em um dia, dentro do horário de funcionamento dela
    public List<IntervaloLivre> horariosLivres(LocalDate data, String referenciaArea) throws RegraDeReservaException {
        AreaDeCultivo area = buscarArea(referenciaArea);

        List<IntervaloLivre> livres = new ArrayList<>();
        LocalTime cursor = area.abertura(); // começa na abertura (polimorfismo)

        // A agenda do dia já vem ordenada por horário de início
        for (Reserva r : agendaDoDia(data, area.getCodigo())) {
            if (r.getInicio().isAfter(cursor)) {
                livres.add(new IntervaloLivre(cursor, r.getInicio()));
            }
            if (r.getFim().isAfter(cursor)) {
                cursor = r.getFim();
            }
        }

        if (cursor.isBefore(area.fechamento())) {
            livres.add(new IntervaloLivre(cursor, area.fechamento()));
        }
        return livres;
    }

    // Total reservado por área: código -> Duration (HashMap, RT8)
    public HashMap<String, Duration> totalPorArea() {
        HashMap<String, Duration> totais = new HashMap<>();
        for (Reserva r : reservas) {
            String codigo = r.getArea().getCodigo();
            totais.put(codigo, totais.getOrDefault(codigo, Duration.ZERO).plus(r.duracao()));
        }
        return totais;
    }

    // Quantidade de solicitantes diferentes (HashSet não guarda repetidos, RT7)
    public int quantidadeSolicitantesDistintos() {
        HashSet<String> solicitantes = new HashSet<>();
        for (Reserva r : reservas) {
            solicitantes.add(r.getSolicitante());
        }
        return solicitantes.size();
    }

    // Resumo de ocupação de cada área, usando o record
    public List<ResumoOcupacao> resumoDeOcupacao() {
        HashMap<String, Duration> totais = totalPorArea();
        List<ResumoOcupacao> resumos = new ArrayList<>();

        for (AreaDeCultivo area : areas.values()) {
            int totalReservas = 0;
            for (Reserva r : reservas) {
                if (r.getArea().getCodigo().equals(area.getCodigo())) {
                    totalReservas++;
                }
            }
            Duration total = totais.getOrDefault(area.getCodigo(), Duration.ZERO);
            resumos.add(new ResumoOcupacao(area.getCodigo(), area.getNome(), totalReservas, total));
        }

        resumos.sort(Comparator.comparing(ResumoOcupacao::codigoArea));
        return resumos;
    }

        // B1: números de cada área em um mês (horas reservadas, quantidade e tempo disponível)
    public List<LinhaRelatorio> relatorioDoMes(YearMonth mes) {
        HashMap<String, Duration> reservadoPorArea = new HashMap<>();
        HashMap<String, Integer> quantidadePorArea = new HashMap<>();

        for (Reserva r : reservas) {
            if (YearMonth.from(r.getData()).equals(mes)) {
                String codigo = r.getArea().getCodigo();
                reservadoPorArea.put(codigo,
                        reservadoPorArea.getOrDefault(codigo, Duration.ZERO).plus(r.duracao()));
                quantidadePorArea.put(codigo, quantidadePorArea.getOrDefault(codigo, 0) + 1);
            }
        }

        List<LinhaRelatorio> linhas = new ArrayList<>();
        for (AreaDeCultivo area : listarAreas()) {
            Duration reservado = reservadoPorArea.getOrDefault(area.getCodigo(), Duration.ZERO);
            int quantidade = quantidadePorArea.getOrDefault(area.getCodigo(), 0);
            // Horas por dia (abertura até fechamento) vezes os dias do mês
            Duration disponivel = Duration.between(area.abertura(), area.fechamento())
                    .multipliedBy(mes.lengthOfMonth());
            linhas.add(new LinhaRelatorio(area.getCodigo(), area.getNome(), quantidade, reservado, disponivel));
        }
        return linhas;
    }
    
    // ---------- Persistência ----------

    // Devolve as reservas em ordem de número (para gravar no arquivo)
    public List<Reserva> listarReservas() {
        List<Reserva> lista = new ArrayList<>(reservas);
        lista.sort(Comparator.comparingInt(Reserva::getNumero));
        return lista;
    }

    // Coloca no gerenciador o que foi lido do arquivo (sem refazer as regras de data)
    public void carregarDados(List<AreaDeCultivo> novasAreas, List<Reserva> novasReservas)
            throws RegraDeReservaException {
        for (AreaDeCultivo area : novasAreas) {
            cadastrarArea(area);
        }
        for (Reserva reserva : novasReservas) {
            reservas.add(reserva);
            // RN7: o próximo número é o maior existente mais um
            if (reserva.getNumero() >= proximoNumero) {
                proximoNumero = reserva.getNumero() + 1;
            }
        }
    }

    // ---------- Apoio para o menu ----------

    public List<AreaDeCultivo> listarAreas() {
        List<AreaDeCultivo> lista = new ArrayList<>(areas.values());
        lista.sort(Comparator.comparing(AreaDeCultivo::getCodigo));
        return lista;
    }

    public int totalAreas() {
        return areas.size();
    }

    public int totalReservas() {
        return reservas.size();
    }

    // ---------- Métodos internos ----------

    private Reserva buscarReserva(int numero) throws RegraDeReservaException {
        for (Reserva r : reservas) {
            if (r.getNumero() == numero) {
                return r;
            }
        }
        throw new RegraDeReservaException("Reserva #" + numero + " não encontrada.");
    }
}