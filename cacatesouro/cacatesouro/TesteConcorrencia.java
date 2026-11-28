import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Teste sem interface gráfica: dois "jogadores" (threads) jogam ao mesmo tempo contra o servidor,
 * cada um tentando casas aleatórias o mais rápido possível. Depois confere se o estado ficou consistente.
 *
 * Uso: java TesteConcorrencia [IP_DO_SERVIDOR]   (o servidor deve estar rodando, com partida nova)
 */
public class TesteConcorrencia {

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        Registry registry = LocateRegistry.getRegistry(host, 1099);
        JogoRemoto jogo = (JogoRemoto) registry.lookup("CacaAoTesouro");

        // --- Cenário 1: terceiro jogador, jogada fora do turno e casa repetida ---
        String id0 = jogo.entrarNaPartida("Ana").token;
        String id1 = jogo.entrarNaPartida("Bia").token;
        try {
            jogo.entrarNaPartida("Carlos");
            System.out.println("FALHOU: terceiro jogador entrou");
        } catch (PartidaCheiaException e) {
            System.out.println("OK  terceiro jogador recusado: " + e.getMessage());
        }
        try {
            jogo.jogar(id1, 0, 0);   // é a vez do jogador 0
            System.out.println("FALHOU: jogada fora do turno aceita");
        } catch (ForaDoTurnoException e) {
            System.out.println("OK  jogada fora do turno recusada: " + e.getMessage());
        }
        try {
            jogo.jogar(id0, 9, 9);
            System.out.println("FALHOU: casa fora da grade aceita");
        } catch (JogadaInvalidaException e) {
            System.out.println("OK  casa fora da grade recusada: " + e.getMessage());
        }

        // --- Cenário 2: os dois jogadores disparam jogadas simultâneas até o jogo acabar ---
        final AtomicInteger aceitas = new AtomicInteger();
        final AtomicInteger recusadasTurno = new AtomicInteger();
        final AtomicInteger recusadasCasa = new AtomicInteger();
        Thread[] jogadores = new Thread[2];
        for (int i = 0; i < 2; i++) {
            final String id = (i == 0) ? id0 : id1;   // tokens devolvidos pelo servidor
            jogadores[i] = new Thread(() -> {
                java.util.Random r = new java.util.Random();
                try {
                    while (!jogo.obterEstado().status.equals("FINALIZADA")) {
                        try {
                            jogo.jogar(id, r.nextInt(5), r.nextInt(5));
                            aceitas.incrementAndGet();
                        } catch (ForaDoTurnoException e) {
                            recusadasTurno.incrementAndGet();
                        } catch (JogadaInvalidaException e) {
                            recusadasCasa.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
        for (Thread t : jogadores) {
            t.start();
        }
        for (Thread t : jogadores) {
            t.join();
        }

        // --- Verificação das invariantes ---
        EstadoJogo fim = jogo.obterEstado();
        int reveladas = 0;
        for (String[] linha : fim.dicas) {
            for (String d : linha) {
                if (d != null) {
                    reveladas++;
                }
            }
        }
        int somaTentativas = fim.tentativas[0] + fim.tentativas[1];
        System.out.println("Jogadas aceitas: " + aceitas.get()
                + " | recusadas por turno: " + recusadasTurno.get()
                + " | recusadas por casa repetida: " + recusadasCasa.get());
        System.out.println("Casas reveladas: " + reveladas + " | soma das tentativas: " + somaTentativas
                + " | tentativas J0=" + fim.tentativas[0] + " J1=" + fim.tentativas[1]);
        System.out.println("Vencedor: " + fim.vencedor + " | tesouro em "
                + fim.tesouroLinha + "," + fim.tesouroColuna);

        boolean consistente = reveladas == somaTentativas
                && aceitas.get() == somaTentativas
                && Math.abs(fim.tentativas[0] - fim.tentativas[1]) <= 1
                && fim.vencedor >= 0
                && fim.dicas[fim.tesouroLinha][fim.tesouroColuna].equals("tesouro");
        System.out.println(consistente ? "RESULTADO: estado consistente" : "RESULTADO: INCONSISTENTE");
        System.exit(consistente ? 0 : 1);
    }
}
