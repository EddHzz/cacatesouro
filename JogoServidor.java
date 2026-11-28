import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Servidor do Caça ao Tesouro. Esta classe é o OBJETO REMOTO: guarda o único estado válido
 * da partida e aplica todas as regras. O cliente nunca decide nada.
 *
 * Cada jogador recebe um token UUID aleatório ao entrar. O token identifica o jogador nas chamadas
 * seguintes e é trocado a cada partida: tokens antigos ou inventados não valem nada.
 *
 * Uso: java JogoServidor [IP_DESTA_MAQUINA]
 */
public class JogoServidor implements JogoRemoto {

    private static final int TAM = 5;                 // grade 5x5
    private static final int PORTA_REGISTRY = 1099;   // porta do RMI Registry
    private static final int PORTA_OBJETO = 1100;     // porta do objeto remoto
    private static final String NOME = "CacaAoTesouro";
    private static final long TEMPO_LIMITE_MS = 5000; // sem sinal de vida por 5 s = abandono

    private final Random sorteio = new Random();

    // ---- Estado da partida (só é acessado dentro de métodos synchronized) ----
    private int partida = 0;                          // número da partida atual (só para o log)
    private final String[] tokens = new String[2];    // token secreto de cada vaga
    private final String[] nomes = new String[2];
    private int jogadores;
    private final String[][] dicas = new String[TAM][TAM];
    private final int[] tentativas = new int[2];
    private final long[] ultimoSinal = new long[2];   // hora do último contato de cada vaga
    private int tesouroLinha;
    private int tesouroColuna;
    private int turno;                                // vaga de quem joga (0 ou 1)
    private String status;
    private int vencedor;                             // vaga do vencedor, ou -1
    private String mensagem;

    public JogoServidor() {
        novaPartida();
    }

    /** Zera o estado e sorteia um novo tesouro. Chamado só de dentro de métodos synchronized. */
    private void novaPartida() {
        partida++;
        jogadores = 0;
        nomes[0] = null;
        nomes[1] = null;
        tokens[0] = null;                             // tokens da partida anterior deixam de valer
        tokens[1] = null;
        tentativas[0] = 0;
        tentativas[1] = 0;
        for (int i = 0; i < TAM; i++) {
            for (int j = 0; j < TAM; j++) {
                dicas[i][j] = null;
            }
        }
        tesouroLinha = sorteio.nextInt(TAM);
        tesouroColuna = sorteio.nextInt(TAM);
        turno = 0;
        vencedor = -1;
        status = "AGUARDANDO";
        mensagem = "Aguardando jogadores...";
        System.out.println("Partida " + partida + ": tesouro sorteado (segredo do servidor): "
                + tesouroLinha + "," + tesouroColuna);
    }

    /** Converte o token recebido do cliente na vaga (0 ou 1); devolve -1 se o token não é da partida atual. */
    private int vagaDe(String token) {
        for (int vaga = 0; vaga < jogadores; vaga++) {
            if (tokens[vaga].equals(token)) {
                return vaga;
            }
        }
        return -1;
    }

    // synchronized = só uma thread por vez executa qualquer método deste objeto (um único "lock").
    @Override
    public synchronized Credencial entrarNaPartida(String nomeJogador) throws PartidaCheiaException {
        if (status.equals("FINALIZADA")) {
            novaPartida();                            // a anterior acabou: quem chega abre outra
        }
        if (jogadores == 2) {
            throw new PartidaCheiaException("A partida já tem dois jogadores.");
        }
        int vaga = jogadores;
        nomes[vaga] = nomeJogador;
        tokens[vaga] = UUID.randomUUID().toString();  // aleatório: não dá para adivinhar o do adversário
        ultimoSinal[vaga] = System.currentTimeMillis();
        jogadores++;
        System.out.println("Jogador " + vaga + " entrou: " + nomeJogador);

        if (jogadores == 2) {
            status = "EM_ANDAMENTO";
            mensagem = "Partida iniciada! Vez de " + nomes[0] + ".";
        } else {
            mensagem = "Aguardando o segundo jogador...";
        }
        return new Credencial(tokens[vaga], vaga);
    }

    @Override
    public synchronized String jogar(String token, int linha, int coluna)
            throws ForaDoTurnoException, JogadaInvalidaException {
        // 1) validações: se alguma falhar, o estado NÃO muda e o cliente recebe a exceção
        if (!status.equals("EM_ANDAMENTO")) {
            throw new JogadaInvalidaException("A partida não está em andamento.");
        }
        int vaga = vagaDe(token);
        if (vaga < 0) {
            throw new JogadaInvalidaException("Jogador não pertence à partida atual.");
        }
        ultimoSinal[vaga] = System.currentTimeMillis();
        if (vaga != turno) {
            throw new ForaDoTurnoException("Não é a sua vez.");
        }
        if (linha < 0 || linha >= TAM || coluna < 0 || coluna >= TAM) {
            throw new JogadaInvalidaException("Casa fora da grade.");
        }
        if (dicas[linha][coluna] != null) {
            throw new JogadaInvalidaException("Essa casa já foi revelada.");
        }

        // 2) distância de Manhattan até o tesouro
        int distancia = Math.abs(linha - tesouroLinha) + Math.abs(coluna - tesouroColuna);
        tentativas[vaga]++;

        // 3) atualiza o estado
        if (distancia == 0) {
            dicas[linha][coluna] = "tesouro";
            status = "FINALIZADA";
            vencedor = vaga;
            mensagem = nomes[vaga] + " encontrou o tesouro!";
            return "tesouro";
        }
        String dica;
        if (distancia <= 2) {
            dica = "quente";
        } else if (distancia <= 4) {
            dica = "morno";
        } else {
            dica = "frio";
        }
        dicas[linha][coluna] = dica;
        turno = 1 - vaga;                            // passa a vez
        mensagem = "Vez de " + nomes[turno] + ".";
        return dica;
    }

    @Override
    public synchronized EstadoJogo obterEstado() {
        // Devolvemos uma CÓPIA: a serialização acontece depois que o método retorna (fora do lock),
        // então não podemos entregar os arrays internos, que outra thread poderia alterar.
        String[][] copia = new String[TAM][TAM];
        for (int i = 0; i < TAM; i++) {
            copia[i] = dicas[i].clone();
        }
        boolean fim = status.equals("FINALIZADA");
        return new EstadoJogo(status, copia, nomes.clone(), tentativas.clone(),
                turno, vencedor,                             // vagas (0 ou 1); nunca os tokens

                fim ? tesouroLinha : -1,                     // o tesouro só é revelado no fim
                fim ? tesouroColuna : -1,
                mensagem);
    }

    @Override
    public synchronized void sair(String token) {
        int vaga = vagaDe(token);
        if (vaga < 0 || status.equals("FINALIZADA")) {
            return;                                   // token inválido/antigo ou partida já encerrada
        }
        encerrarPorSaida(vaga, " saiu. ");
    }

    @Override
    public synchronized void sinalDeVida(String token) {
        int vaga = vagaDe(token);
        if (vaga >= 0) {
            ultimoSinal[vaga] = System.currentTimeMillis();
        }
    }

    /** Executado a cada 1 s por uma thread do servidor: quem ficou sem sinal de vida abandonou. */
    private synchronized void verificarAbandono() {
        if (status.equals("FINALIZADA")) {
            return;
        }
        long agora = System.currentTimeMillis();
        for (int vaga = 0; vaga < jogadores; vaga++) {
            if (agora - ultimoSinal[vaga] > TEMPO_LIMITE_MS) {
                encerrarPorSaida(vaga, " perdeu a conexão. ");
                return;
            }
        }
    }

    /** Saída voluntária ou por tempo esgotado. Chamado só de dentro de métodos synchronized. */
    private void encerrarPorSaida(int vaga, String motivo) {
        if (jogadores == 2) {
            status = "FINALIZADA";
            vencedor = 1 - vaga;
            mensagem = nomes[vaga] + motivo + nomes[vencedor] + " venceu!";
            System.out.println(mensagem);
        } else {
            // estava sozinho esperando: a partida volta a aceitar jogadores do zero
            System.out.println(nomes[vaga] + motivo + "A partida volta a aguardar jogadores.");
            novaPartida();
        }
    }

    public static void main(String[] args) throws Exception {
        // IP da máquina servidora: sem isso o stub entregue aos clientes pode apontar para o endereço errado
        if (args.length > 0) {
            System.setProperty("java.rmi.server.hostname", args[0]);
        }
        JogoServidor jogo = new JogoServidor();

        // exporta o objeto na porta fixa 1100 (gera o stub) e cria o Registry na 1099
        JogoRemoto stub = (JogoRemoto) UnicastRemoteObject.exportObject(jogo, PORTA_OBJETO);
        Registry registry = LocateRegistry.createRegistry(PORTA_REGISTRY);
        registry.rebind(NOME, stub);                 // bind: associa o nome ao stub

        // uma thread do próprio servidor confere os sinais de vida a cada 1 s
        ScheduledExecutorService verificador = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "verificador-abandono");
            t.setDaemon(true);
            return t;
        });
        verificador.scheduleAtFixedRate(jogo::verificarAbandono, 1, 1, TimeUnit.SECONDS);

        System.out.println("Servidor pronto. Registry na porta " + PORTA_REGISTRY
                + ", objeto na porta " + PORTA_OBJETO + ".");
    }
}
