package br.edu.ifpe.reservas.app;

import br.edu.ifpe.reservas.excecao.ConflitoDeHorarioException;
import br.edu.ifpe.reservas.excecao.RegraDeReservaException;
import br.edu.ifpe.reservas.modelo.AreaDeCultivo;
import br.edu.ifpe.reservas.modelo.Estufa;
import br.edu.ifpe.reservas.modelo.Horta;
import br.edu.ifpe.reservas.modelo.IntervaloLivre;
import br.edu.ifpe.reservas.modelo.Reserva;
import br.edu.ifpe.reservas.modelo.ResultadoImportacao;
import br.edu.ifpe.reservas.modelo.ResumoOcupacao;
import br.edu.ifpe.reservas.modelo.Viveiro;
import br.edu.ifpe.reservas.persistencia.RegistroLog;
import br.edu.ifpe.reservas.persistencia.RepositorioCsv;
import br.edu.ifpe.reservas.servico.GerenciadorReservas;
import br.edu.ifpe.reservas.servico.ImportadorReservas;
import br.edu.ifpe.reservas.modelo.LinhaRelatorio;
import br.edu.ifpe.reservas.persistencia.GravadorRelatorio;

import java.time.YearMonth;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Scanner;

public class App {
    private static final Scanner teclado = new Scanner(System.in);
    private static final GerenciadorReservas gerenciador = new GerenciadorReservas();
    private static final ImportadorReservas importador = new ImportadorReservas(gerenciador);
    private static final RepositorioCsv repositorio = new RepositorioCsv(Path.of("dados"));
    private static final RegistroLog log = new RegistroLog(Path.of("log.txt"));
    private static final GravadorRelatorio gravadorRelatorio = new GravadorRelatorio(Path.of("relatorios"));

    // Fica false se a leitura dos arquivos falhar: assim não sobrescrevemos o que está no disco
    private static boolean podeSalvar = true;

    public static void main(String[] args) {
        registrar("Programa iniciado");
        carregarDados();
        if (gerenciador.totalAreas() == 0) {
            carregarAreasDeExemplo(); // primeira execução, sem arquivos
        }

        boolean rodando = true;
        while (rodando) {
            mostrarMenu();
            if (!teclado.hasNextLine()) {
                salvarDados(); 
                registrar("Entrada encerrada");
                break;
            }
            String opcao = teclado.nextLine().trim();

            try {
                switch (opcao) {
                    case "1" -> cadastrarArea();
                    case "2" -> listarAreas();
                    case "3" -> reservar();
                    case "4" -> cancelar();
                    case "5" -> mostrarAgenda();
                    case "6" -> mostrarConsultas();
                    case "7" -> importarReservas();
                    case "8" -> mostrarHorariosLivres();
                    case "9" -> gerarRelatorio();
                    case "10" -> {
                        if (salvarDados()) {
                            System.out.println("Até logo!");
                            registrar("Programa encerrado");
                            rodando = false;
                        }
                    }
                    default -> System.out.println("Opção inválida. Escolha de 1 a 10.");
                }
            } catch (RegraDeReservaException | ConflitoDeHorarioException
                     | IllegalArgumentException | IOException e) {
                System.out.println("Não foi possível: " + e.getMessage());
                registrar("Operação recusada (opção " + opcao + "): " + e.getMessage());
            }
        }
    }

    // ---------- Log ----------

    // Só o App chama LocalDateTime.now()
    private static void registrar(String operacao) {
        log.registrar(LocalDateTime.now(), operacao);
    }

    // ---------- Persistência ----------

    private static void carregarDados() {
        try {
            List<AreaDeCultivo> areas = repositorio.carregarAreas();
            List<Reserva> reservas = repositorio.carregarReservas(areas);
            gerenciador.carregarDados(areas, reservas);
            if (!areas.isEmpty()) {
                System.out.println("Dados carregados: " + areas.size() + " área(s) e "
                        + reservas.size() + " reserva(s).");
                registrar("Dados carregados: " + areas.size() + " área(s) e " + reservas.size() + " reserva(s)");
            }
        } catch (IOException | RegraDeReservaException e) {
            podeSalvar = false;
            System.out.println("Não consegui carregar os dados: " + e.getMessage());
            System.out.println("Vou começar sem eles e não vou gravar nada ao sair, para não apagar os arquivos.");
            registrar("Falha ao carregar os dados: " + e.getMessage());
        }
    }

    // Devolve true se pode sair (gravou, ou não devia gravar)
    private static boolean salvarDados() {
        if (!podeSalvar) {
            System.out.println("Os dados não foram gravados (os arquivos tinham erro).");
            registrar("Dados não gravados (os arquivos tinham erro)");
            return true;
        }
        try {
            repositorio.salvar(gerenciador.listarAreas(), gerenciador.listarReservas());
            System.out.println("Dados gravados na pasta dados/.");
            registrar("Dados gravados");
            return true;
        } catch (IOException e) {
            System.out.println("Não foi possível gravar os dados: " + e.getMessage());
            registrar("Falha ao gravar os dados: " + e.getMessage());
            return false;
        }
    }

    // ---------- Menu ----------

    private static void mostrarMenu() {
        System.out.println();
        System.out.println("Hoje: " + Reserva.formatarData(LocalDate.now())
                + " | Áreas: " + gerenciador.totalAreas()
                + " | Reservas: " + gerenciador.totalReservas());
        System.out.println("1. Cadastrar área   2. Listar áreas    3. Reservar  4. Cancelar");
        System.out.println("5. Agenda do dia    6. Consultas       7. Importar CSV");
        System.out.println("8. Horários livres  9. Gerar relatório  10. Sair");
        System.out.print("Opção: ");
    }

    // ---------- Opções ----------

    private static void cadastrarArea() throws RegraDeReservaException {
        System.out.println("Tipo: 1. Horta  2. Estufa  3. Viveiro");
        String tipo = lerTexto("Tipo: ");
        String codigo = lerTexto("Código: ").toUpperCase();
        String nome = lerTexto("Nome: ");
        int capacidade = lerInteiro("Capacidade: ");

        AreaDeCultivo area = switch (tipo) {
            case "1" -> new Horta(codigo, nome, capacidade);
            case "2" -> new Estufa(codigo, nome, capacidade);
            case "3" -> new Viveiro(codigo, nome, capacidade);
            default -> throw new RegraDeReservaException("Tipo inválido. Escolha 1, 2 ou 3.");
        };

        gerenciador.cadastrarArea(area);
        System.out.println("Área cadastrada: " + descreverArea(area));
        registrar("Área cadastrada: " + area.tipo() + " " + area.getCodigo());
    }

    private static void listarAreas() {
        List<AreaDeCultivo> areas = gerenciador.listarAreas();
        if (areas.isEmpty()) {
            System.out.println("Nenhuma área cadastrada.");
            return;
        }
        for (AreaDeCultivo area : areas) {
            System.out.println("  " + descreverArea(area));
        }
    }

    private static void reservar() throws RegraDeReservaException, ConflitoDeHorarioException {
        listarAreas();
        String area = lerTexto("Área (código, nome ou tipo): ");
        String solicitante = lerTexto("Solicitante: ");
        LocalDate data = Reserva.converterData(lerTexto("Data (dd/MM/yyyy): "));
        LocalTime inicio = Reserva.converterHora(lerTexto("Início (HH:mm): "));
        LocalTime fim = Reserva.converterHora(lerTexto("Fim (HH:mm): "));
        String finalidade = lerTexto("Finalidade: ");

        Reserva reserva = gerenciador.reservar(area, solicitante, data, inicio, fim, finalidade, LocalDate.now());
        System.out.println("Reserva confirmada: " + descreverReserva(reserva));
        registrar("Reserva criada: #" + reserva.getNumero() + " " + reserva.getArea().getCodigo() + " em "
                + Reserva.formatarData(data) + " " + Reserva.formatarHora(inicio)
                + "-" + Reserva.formatarHora(fim));
    }

    private static void cancelar() throws RegraDeReservaException {
        int numero = lerInteiro("Número da reserva: ");
        gerenciador.cancelar(numero);
        System.out.println("Reserva #" + numero + " cancelada.");
        registrar("Reserva cancelada: #" + numero);
    }

    private static void mostrarAgenda() throws RegraDeReservaException {
        LocalDate data = Reserva.converterData(lerTexto("Data (dd/MM/yyyy): "));
        String referencia = lerTexto("Área (código, nome ou tipo, ou Enter para todas): ");

        // Usa o método sobrecarregado: com ou sem a área
        List<Reserva> agenda;
        String descricaoArea;
        if (referencia.isEmpty()) {
            agenda = gerenciador.agendaDoDia(data);
            descricaoArea = "todas as áreas";
        } else {
            AreaDeCultivo area = gerenciador.buscarArea(referencia);
            agenda = gerenciador.agendaDoDia(data, area.getCodigo());
            descricaoArea = area.getCodigo();
        }
        
        registrar("Agenda consultada: " + Reserva.formatarData(data) + " (" + descricaoArea + ")");

        if (agenda.isEmpty()) {
            System.out.println("Nenhuma reserva nesse dia.");
            return;
        }
        for (Reserva r : agenda) {
            System.out.println("  " + descreverReserva(r));
        }
    }

    private static void mostrarConsultas() {
        System.out.println("Ocupação por área:");
        for (ResumoOcupacao resumo : gerenciador.resumoDeOcupacao()) {
            System.out.println("  " + resumo.codigoArea() + " | " + resumo.nomeArea() + " | "
                    + resumo.totalReservas() + " reserva(s) | " + resumo.horasFormatadas());
        }
        System.out.println("Solicitantes diferentes: " + gerenciador.quantidadeSolicitantesDistintos());
        registrar("Consultas exibidas");
    }

    // B2: importa reservas de um CSV, ignorando as linhas inválidas
    private static void importarReservas() throws RegraDeReservaException, IOException {
        System.out.println("Formato de cada linha: codigoArea;solicitante;dd/MM/yyyy;HH:mm;HH:mm;finalidade");
        String caminho = lerTexto("Caminho do arquivo CSV: ");
        if (caminho.isEmpty()) {
            throw new RegraDeReservaException("Informe o caminho do arquivo.");
        }

        List<String> linhas;
        try {
            linhas = repositorio.lerLinhasDeImportacao(Path.of(caminho));
        } catch (NoSuchFileException e) {
            throw new RegraDeReservaException("Arquivo não encontrado: " + caminho);
        }

        ResultadoImportacao resultado = importador.importar(linhas, LocalDate.now());

        System.out.println("Importação concluída: " + resultado.importadas() + " reserva(s) importada(s), "
                + resultado.descartadas() + " linha(s) descartada(s).");
        for (String motivo : resultado.motivos()) {
            System.out.println("  descartada: " + motivo);
        }
        registrar("Importação de " + caminho + ": " + resultado.importadas()
                + " importada(s), " + resultado.descartadas() + " descartada(s)");
    }

 // B4: mostra os intervalos livres de uma área em um dia
    private static void mostrarHorariosLivres() throws RegraDeReservaException {
        listarAreas();
        AreaDeCultivo area = gerenciador.buscarArea(lerTexto("Área (código, nome ou tipo): "));
        LocalDate data = Reserva.converterData(lerTexto("Data (dd/MM/yyyy): "));

        //AreaDeCultivo area = gerenciador.buscarArea(referencia); 
        // significa que 
        List<IntervaloLivre> livres = gerenciador.horariosLivres(data, area.getCodigo());
        registrar("Horários livres consultados: " + area.getCodigo() + " em " + Reserva.formatarData(data));

        if (livres.isEmpty()) {
            System.out.println("Nenhum horário livre nesse dia.");
            return;
        }
        System.out.println("Horários livres de " + area.getNome() + " em " + Reserva.formatarData(data) + ":");
        for (IntervaloLivre intervalo : livres) {
            System.out.println("  " + Reserva.formatarHora(intervalo.inicio())
                    + "-" + Reserva.formatarHora(intervalo.fim())
                    + " (" + Reserva.formatarDuracao(intervalo.duracao()) + ")");
        }
    }

        // B1: gera o relatório de um mês em relatorios/AAAA-MM.txt
    private static void gerarRelatorio() throws RegraDeReservaException, IOException {
        YearMonth mes = Reserva.converterMes(lerTexto("Mês (MM/yyyy): "));
        List<LinhaRelatorio> linhas = gerenciador.relatorioDoMes(mes);
        Path arquivo = gravadorRelatorio.gravar(mes, linhas);

        for (String linha : GravadorRelatorio.montarTexto(mes, linhas)) {
            System.out.println("  " + linha);
        }
        System.out.println("Relatório gravado em " + arquivo);
        registrar("Relatório mensal gerado: " + mes + " (" + arquivo + ")");
    }

    // ---------- Leitura de dados ----------

    private static String lerTexto(String mensagem) {
        System.out.print(mensagem);
        return teclado.nextLine().trim();
    }

    private static int lerInteiro(String mensagem) throws RegraDeReservaException {
        String texto = lerTexto(mensagem);
        try {
            return Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            throw new RegraDeReservaException("Digite um número inteiro válido.");
        }
    }

    // ---------- Textos de saída ----------

    private static String descreverArea(AreaDeCultivo area) {
        return area.tipo() + " " + area.getCodigo() + " | " + area.getNome()
                + " | capacidade " + area.getCapacidade()
                + " | " + Reserva.formatarHora(area.abertura())
                + "-" + Reserva.formatarHora(area.fechamento())
                + " | máx. " + area.duracaoMaxima().toMinutes() + " min"
                + " | antecedência mín. " + area.antecedenciaMinimaDias() + " dia(s)";
    }

    private static String descreverReserva(Reserva r) {
        return "#" + r.getNumero() + " " + r.getArea().getNome()
                + " | " + Reserva.formatarData(r.getData()) + " "
                + Reserva.formatarHora(r.getInicio()) + "-" + Reserva.formatarHora(r.getFim())
                + " | " + r.getSolicitante() + " | " + r.getFinalidade();
    }

    // ---------- Áreas de exemplo (só na primeira vez) ----------

    private static void carregarAreasDeExemplo() {
        try {
            gerenciador.cadastrarArea(new Horta("HOR01", "Horta Central", 20));
            gerenciador.cadastrarArea(new Estufa("EST01", "Estufa de Mudas", 10));
            gerenciador.cadastrarArea(new Viveiro("VIV01", "Viveiro Norte", 15));
        } catch (RegraDeReservaException e) {
            System.out.println("Erro ao carregar áreas de exemplo: " + e.getMessage());
        }
    }
}