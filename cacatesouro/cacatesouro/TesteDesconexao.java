import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Simula cenários de desconexão (sem interface gráfica).
 *
 * Uso (com o servidor rodando e partida nova):
 *   java TesteDesconexao sair   -> um jogador chama sair(); o adversário deve vencer
 *   java TesteDesconexao cair   -> durante a espera de 3 s, encerre o servidor (Ctrl+C);
 *                                  a chamada seguinte deve falhar com ConnectException
 *   java TesteDesconexao sumir  -> só a Bia manda sinal de vida; após o tempo limite (5 s)
 *                                  o servidor declara que a Ana abandonou e a Bia vence
 */
public class TesteDesconexao {

    public static void main(String[] args) throws Exception {
        Registry registry = LocateRegistry.getRegistry("localhost", 1099);
        JogoRemoto jogo = (JogoRemoto) registry.lookup("CacaAoTesouro");
        String cenario = args.length > 0 ? args[0] : "sair";

        if (cenario.equals("sair")) {
            String id0 = jogo.entrarNaPartida("Ana").token;
            String id1 = jogo.entrarNaPartida("Bia").token;
            jogo.sair(id0);
            EstadoJogo estado = jogo.obterEstado();
            System.out.println("status=" + estado.status + " vencedor=" + estado.vencedor
                    + " mensagem=" + estado.mensagem);
            try {
                jogo.jogar(id1, 0, 0);
            } catch (JogadaInvalidaException e) {
                System.out.println("jogada apos o fim recusada: " + e.getMessage());
            }
        } else if (cenario.equals("sumir")) {
            jogo.entrarNaPartida("Ana");              // a Ana "trava": nunca mais chama o servidor
            String id1 = jogo.entrarNaPartida("Bia").token;
            for (int i = 0; i < 8; i++) {            // a Bia continua fazendo polling por 8 s
                jogo.sinalDeVida(id1);
                EstadoJogo estado = jogo.obterEstado();
                System.out.println((i + 1) + " s: status=" + estado.status + " | " + estado.mensagem);
                Thread.sleep(1000);
            }
            EstadoJogo estado = jogo.obterEstado();
            System.out.println("vencedor=" + estado.vencedor + " (vaga da Bia = 1, da Ana = 0)");
        } else {
            jogo.entrarNaPartida("Ana");
            System.out.println("Conectado. Encerre o servidor agora (tem 3 segundos)...");
            Thread.sleep(3000);
            try {
                jogo.obterEstado();
                System.out.println("Sem erro (o servidor ainda está no ar).");
            } catch (Exception e) {
                System.out.println("Exceção recebida: " + e.getClass().getName());
            }
        }
        System.exit(0);
    }
}
