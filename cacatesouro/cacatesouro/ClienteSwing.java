import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;

/**
 * Cliente (frontend) do Caça ao Tesouro. Só mostra o estado e repassa os cliques ao servidor.
 *
 * As chamadas remotas rodam FORA da thread da interface (EDT), em um SwingWorker:
 * assim a janela não congela se a rede ou o servidor demorarem para responder.
 *
 * Uso: java ClienteSwing [IP_DO_SERVIDOR]   (sem argumento usa "localhost")
 */
public class ClienteSwing extends JFrame {

    private static final int TAM = 5;

    private final JogoRemoto jogo;       // este objeto é o STUB: chamar um método dele é chamar o servidor
    private final String meuToken;   // segredo recebido ao entrar: identifica este jogador no servidor
    private final int minhaVaga;     // 0 ou 1: posição deste jogador no EstadoJogo
    private final String meuNome;
    private final JButton[][] botoes = new JButton[TAM][TAM];
    private final JLabel lblMensagem = new JLabel("", SwingConstants.CENTER);
    private final JLabel lblPlacar = new JLabel("", SwingConstants.CENTER);
    private Timer timerPolling;

    // Estes campos só são lidos e alterados na EDT (thread da interface).
    private boolean consultaEmAndamento = false;   // evita empilhar consultas se o servidor estiver lento
    private boolean jogadaEmAndamento = false;     // bloqueia a grade enquanto a jogada não volta
    private boolean conexaoPerdida = false;        // mostra o aviso de conexão uma única vez
    private boolean fimMostrado = false;           // mostra o resultado final uma única vez
    private EstadoJogo ultimoEstado;

    public ClienteSwing(JogoRemoto jogo, Credencial credencial, String meuNome) {
        super("Caça ao Tesouro - " + meuNome);
        this.jogo = jogo;
        this.meuToken = credencial.token;
        this.minhaVaga = credencial.vaga;
        this.meuNome = meuNome;

        lblMensagem.setFont(new Font("SansSerif", Font.BOLD, 16));
        JPanel topo = new JPanel(new GridLayout(2, 1));
        topo.add(lblMensagem);
        topo.add(lblPlacar);

        JPanel grade = new JPanel(new GridLayout(TAM, TAM, 4, 4));
        for (int l = 0; l < TAM; l++) {
            for (int c = 0; c < TAM; c++) {
                JButton b = new JButton();
                b.setOpaque(true);
                b.setFont(new Font("SansSerif", Font.BOLD, 12));
                b.setEnabled(false);
                final int linha = l;
                final int coluna = c;
                b.addActionListener(e -> clicar(linha, coluna));
                botoes[l][c] = b;
                grade.add(b);
            }
        }

        add(topo, BorderLayout.NORTH);
        add(grade, BorderLayout.CENTER);
        setSize(480, 520);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        lblMensagem.setText("Conectando...");

        // ao fechar a janela, avisa o servidor que o jogador saiu
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                fecharJanela();
            }
        });

        // POLLING: a cada 1 segundo pergunta o estado ao servidor (é assim que vemos a jogada do adversário)
        timerPolling = new Timer(1000, e -> atualizarTela());
        timerPolling.start();
        atualizarTela();
    }

    /**
     * Executa uma chamada remota em segundo plano e devolve o resultado na EDT.
     * Em caso de exceção, entrega a exceção original (sem o invólucro do SwingWorker).
     */
    private <T> void chamarRemoto(Callable<T> chamada, Consumer<T> aoTerminar, Consumer<Exception> aoFalhar) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return chamada.call();
            }

            @Override
            protected void done() {
                try {
                    aoTerminar.accept(get());
                } catch (ExecutionException ex) {
                    Throwable causa = ex.getCause();
                    aoFalhar.accept(causa instanceof Exception ? (Exception) causa : new Exception(causa));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    /** Clique do jogador: manda a jogada ao servidor (chamada remota pelo stub). */
    private void clicar(int linha, int coluna) {
        if (jogadaEmAndamento || conexaoPerdida) {
            return;
        }
        jogadaEmAndamento = true;
        habilitarGrade(false);
        lblMensagem.setText("Enviando jogada...");

        chamarRemoto(() -> jogo.jogar(meuToken, linha, coluna),
                dica -> {
                    jogadaEmAndamento = false;
                    atualizarTela();
                },
                ex -> {
                    jogadaEmAndamento = false;
                    if (ex instanceof ForaDoTurnoException || ex instanceof JogadaInvalidaException) {
                        lblMensagem.setText(ex.getMessage());   // exceção de negócio vinda do servidor
                        atualizarTela();
                    } else {
                        erroDeConexao(ex);                      // RemoteException: rede ou servidor caiu
                    }
                });
    }

    /** Pede o estado ao servidor (em segundo plano) e redesenha a grade quando a resposta chega. */
    private void atualizarTela() {
        if (consultaEmAndamento || conexaoPerdida) {
            return;
        }
        consultaEmAndamento = true;
        chamarRemoto(() -> {
                    jogo.sinalDeVida(meuToken);   // avisa o servidor que este cliente continua conectado
                    return jogo.obterEstado();
                },
                estado -> {
                    consultaEmAndamento = false;
                    desenhar(estado);
                },
                ex -> {
                    consultaEmAndamento = false;
                    erroDeConexao(ex);
                });
    }

    private void desenhar(EstadoJogo estado) {
        ultimoEstado = estado;
        for (int l = 0; l < TAM; l++) {
            for (int c = 0; c < TAM; c++) {
                String dica = estado.dicas[l][c];
                JButton b = botoes[l][c];
                b.setText(dica == null ? "" : dica);
                b.setBackground(corDaDica(dica));
            }
        }
        habilitarGrade(true);
        if (estado.tesouroLinha >= 0) {   // fim de jogo: o servidor revelou o tesouro
            botoes[estado.tesouroLinha][estado.tesouroColuna].setText("TESOURO");
            botoes[estado.tesouroLinha][estado.tesouroColuna].setBackground(corDaDica("tesouro"));
        }

        if (!jogadaEmAndamento) {
            lblMensagem.setText(estado.mensagem);
        }
        String nome0 = estado.nomes[0] == null ? "-" : estado.nomes[0];
        String nome1 = estado.nomes[1] == null ? "-" : estado.nomes[1];
        lblPlacar.setText(nome0 + ": " + estado.tentativas[0] + " jogadas   |   "
                + nome1 + ": " + estado.tentativas[1] + " jogadas");

        if (estado.status.equals("FINALIZADA")) {
            timerPolling.stop();
            mostrarResultado(estado);
        }
    }

    /** Liga as casas não reveladas só quando é a vez deste jogador e não há jogada pendente. */
    private void habilitarGrade(boolean permitir) {
        boolean pode = permitir && !jogadaEmAndamento && ultimoEstado != null && podeJogar(ultimoEstado);
        for (int l = 0; l < TAM; l++) {
            for (int c = 0; c < TAM; c++) {
                boolean revelada = ultimoEstado != null && ultimoEstado.dicas[l][c] != null;
                botoes[l][c].setEnabled(pode && !revelada);
            }
        }
    }

    private boolean podeJogar(EstadoJogo estado) {
        return estado.status.equals("EM_ANDAMENTO") && estado.turno == minhaVaga;
    }

    /** Janela de fim de jogo: vencedor, posição do tesouro e tentativas de cada um. */
    private void mostrarResultado(EstadoJogo estado) {
        if (fimMostrado) {
            return;
        }
        fimMostrado = true;

        String titulo;
        if (estado.vencedor == minhaVaga) {
            titulo = "Você venceu!";
        } else if (estado.vencedor >= 0) {
            titulo = "Você perdeu. " + estado.nomes[estado.vencedor] + " venceu.";
        } else {
            titulo = "Partida encerrada.";
        }
        StringBuilder texto = new StringBuilder(titulo).append("\n\n").append(estado.mensagem);
        if (estado.tesouroLinha >= 0) {
            texto.append("\nTesouro na linha ").append(estado.tesouroLinha + 1)
                 .append(", coluna ").append(estado.tesouroColuna + 1).append(".");
        }
        for (int i = 0; i < 2; i++) {
            if (estado.nomes[i] != null) {
                texto.append("\n").append(estado.nomes[i]).append(": ")
                     .append(estado.tentativas[i]).append(" tentativa(s)");
            }
        }
        Object[] opcoes = {"Jogar de novo", "Fechar o jogo", "Ver o tabuleiro"};
        int escolha = JOptionPane.showOptionDialog(this, texto.toString(), "Fim de jogo",
                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, opcoes, opcoes[0]);
        if (escolha == 0) {
            jogarDeNovo();
        } else if (escolha == 1) {
            fecharJanela();
        }
    }

    /** Entra numa nova partida com o mesmo nome e o mesmo stub, e troca a janela. */
    private void jogarDeNovo() {
        lblMensagem.setText("Entrando em uma nova partida...");
        chamarRemoto(() -> jogo.entrarNaPartida(meuNome),
                novaCredencial -> {
                    ClienteSwing nova = new ClienteSwing(jogo, novaCredencial, meuNome);
                    nova.setLocation(getLocation());
                    nova.setVisible(true);
                    dispose();
                },
                ex -> {
                    if (ex instanceof PartidaCheiaException) {
                        JOptionPane.showMessageDialog(this, ex.getMessage() + "\nTente de novo em instantes.");
                        fimMostrado = false;
                        mostrarResultado(ultimoEstado);
                    } else {
                        erroDeConexao(ex);
                    }
                });
    }

    /** Avisa o servidor (em segundo plano, com limite de 2 s) e encerra o cliente. */
    private void fecharJanela() {
        timerPolling.stop();
        Thread aviso = new Thread(() -> {
            try {
                jogo.sair(meuToken);   // se a partida já terminou, o servidor ignora
            } catch (Exception ex) {
                // servidor fora do ar: não há o que fazer, apenas fecha
            }
        });
        aviso.setDaemon(true);
        aviso.start();
        try {
            aviso.join(2000);       // não deixa a janela presa se a rede não responder
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        dispose();
        System.exit(0);
    }

    private Color corDaDica(String dica) {
        if (dica == null) {
            return new Color(230, 230, 230);
        }
        switch (dica) {
            case "quente":  return new Color(240, 120, 100);
            case "morno":   return new Color(250, 200, 100);
            case "frio":    return new Color(130, 180, 240);
            default:        return new Color(255, 215, 0);   // tesouro
        }
    }

    private void erroDeConexao(Exception ex) {
        if (conexaoPerdida) {
            return;
        }
        conexaoPerdida = true;
        timerPolling.stop();
        habilitarGrade(false);
        lblMensagem.setText("Conexão com o servidor perdida.");
        JOptionPane.showMessageDialog(this, "Conexão com o servidor perdida:\n" + ex.getMessage());
    }

    public static void main(String[] args) throws Exception {
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        UIManager.put("Button.disabledText", Color.BLACK);   // texto legível nas casas já reveladas
        String host = args.length > 0 ? args[0] : "localhost";

        String nome = JOptionPane.showInputDialog(null, "Seu nome:");
        if (nome == null || nome.trim().isEmpty()) {
            System.exit(0);
        }
        try {
            // LOOKUP: pergunta ao Registry (porta 1099) pelo nome e recebe o stub
            Registry registry = LocateRegistry.getRegistry(host, 1099);
            JogoRemoto jogo = (JogoRemoto) registry.lookup("CacaAoTesouro");
            Credencial credencial = jogo.entrarNaPartida(nome.trim());
            SwingUtilities.invokeLater(() -> new ClienteSwing(jogo, credencial, nome.trim()).setVisible(true));
        } catch (PartidaCheiaException ex) {
            JOptionPane.showMessageDialog(null, ex.getMessage());
            System.exit(0);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(null, "Não foi possível conectar ao servidor em " + host
                    + ":\n" + ex.getMessage());
            System.exit(0);
        }
    }
}
