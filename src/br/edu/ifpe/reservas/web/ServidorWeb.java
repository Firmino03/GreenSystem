package br.edu.ifpe.reservas.web;

import br.edu.ifpe.reservas.excecao.*;
import br.edu.ifpe.reservas.modelo.*;
import br.edu.ifpe.reservas.persistencia.*;
import br.edu.ifpe.reservas.servico.GerenciadorReservas;
import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;

// Front end web: só traduz pedidos do navegador para o GerenciadorReservas
public class ServidorWeb {
    private static final GerenciadorReservas gerenciador = new GerenciadorReservas();
    private static final RepositorioCsv repositorio = new RepositorioCsv(Path.of("dados"));
    private static final RegistroLog log = new RegistroLog(Path.of("log.txt"));

    public static void main(String[] args) throws Exception {
        // se a leitura falhar, o programa para aqui e nada é sobrescrito
        List<AreaDeCultivo> areas = repositorio.carregarAreas();
        gerenciador.carregarDados(areas, repositorio.carregarReservas(areas));

        HttpServer servidor = HttpServer.create(new InetSocketAddress("0.0.0.0", Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"))), 0);
        servidor.createContext("/", ServidorWeb::atender);
        servidor.start(); // sem executor: um pedido por vez
        System.out.println("Abra http://localhost:8080 (Ctrl+C para parar)");
    }

    private static void atender(HttpExchange troca) throws IOException {
        String rota = troca.getRequestURI().getPath();
        try {
            if (rota.equals("/")) {
                responder(troca, 200, "text/html", Files.readString(Path.of("web/index.html")));
                return;
            }
            boolean post = troca.getRequestMethod().equals("POST");
            // impede que outros sites enviem formulários para o seu servidor
            if (post && troca.getRequestHeaders().getFirst("X-GreenSystem") == null) {
                responder(troca, 403, "text/plain", "Pedido recusado.");
                return;
            }
            String dados = post
                    ? new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)
                    : troca.getRequestURI().getRawQuery();
            Map<String, String> p = parametros(dados);
            String resposta;

            if (rota.equals("/api/dia")) {
                resposta = dia(LocalDate.parse(p.get("data")));
            } else if (rota.equals("/api/relatorio")) {
                YearMonth mes = YearMonth.parse(p.get("mes"));
                resposta = texto(String.join("\n",
                        GravadorRelatorio.montarTexto(mes, gerenciador.relatorioDoMes(mes))));
            } else if (post && rota.equals("/api/reservar")) {
                Reserva r = gerenciador.reservar(p.get("area"), p.get("solicitante"),
                        LocalDate.parse(p.get("data")), Reserva.converterHora(p.get("inicio")),
                        Reserva.converterHora(p.get("fim")), p.get("finalidade"), LocalDate.now());
                salvar("Reserva criada: #" + r.getNumero() + " " + r.getArea().getCodigo());
                resposta = texto("Reserva #" + r.getNumero() + " criada.");
            } else if (post && rota.equals("/api/cancelar")) {
                int numero = Integer.parseInt(p.get("numero"));
                gerenciador.cancelar(numero);
                salvar("Reserva cancelada: #" + numero);
                resposta = texto("Reserva #" + numero + " cancelada.");
            } else {
                responder(troca, 404, "text/plain", "Não encontrado.");
                return;
            }
            responder(troca, 200, "application/json", resposta);
        } catch (RegraDeReservaException | ConflitoDeHorarioException e) {
            log.registrar(LocalDateTime.now(), "Operação recusada: " + e.getMessage());
            responder(troca, 400, "application/json", texto(e.getMessage()));
        } catch (IOException e) {
            responder(troca, 500, "application/json", texto("Erro de arquivo: " + e.getMessage()));
        } catch (RuntimeException e) {
            responder(troca, 400, "application/json", texto("Confira os campos preenchidos."));
        }
    }

    private static void salvar(String operacao) throws IOException {
        repositorio.salvar(gerenciador.listarAreas(), gerenciador.listarReservas());
        log.registrar(LocalDateTime.now(), operacao);
    }

    private static String dia(LocalDate data) {
        List<String> areas = new ArrayList<>();
        for (AreaDeCultivo a : gerenciador.listarAreas()) {
            List<String> reservas = new ArrayList<>();
            for (Reserva r : gerenciador.agendaDoDia(data)) {
                if (r.getArea().getCodigo().equals(a.getCodigo())) {
                    reservas.add("{\"numero\":" + r.getNumero() + ",\"quem\":" + json(r.getSolicitante())
                            + ",\"para\":" + json(r.getFinalidade()) + ",\"inicio\":\"" + r.getInicio()
                            + "\",\"fim\":\"" + r.getFim() + "\"}");
                }
            }
            areas.add("{\"codigo\":" + json(a.getCodigo()) + ",\"nome\":" + json(a.getNome())
                    + ",\"abre\":\"" + a.abertura() + "\",\"fecha\":\"" + a.fechamento()
                    + "\",\"max\":" + a.duracaoMaxima().toMinutes()
                    + ",\"antecedencia\":" + a.antecedenciaMinimaDias()
                    + ",\"reservas\":[" + String.join(",", reservas) + "]}");
        }
        return "[" + String.join(",", areas) + "]";
    }

    private static String json(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }

    private static String texto(String mensagem) {
        return "{\"texto\":" + json(mensagem) + "}";
    }

    private static Map<String, String> parametros(String dados) {
        Map<String, String> mapa = new HashMap<>();
        if (dados == null) return mapa;
        for (String par : dados.split("&")) {
            String[] kv = par.split("=", 2);
            if (kv.length == 2) mapa.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return mapa;
    }

    private static void responder(HttpExchange troca, int status, String tipo, String corpo) throws IOException {
        byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().set("Content-Type", tipo + "; charset=utf-8");
        troca.sendResponseHeaders(status, bytes.length);
        try (var saida = troca.getResponseBody()) {
            saida.write(bytes);
        }
    }
}
