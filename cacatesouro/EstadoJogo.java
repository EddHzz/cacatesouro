import java.io.Serializable;

/**
 * Foto do estado da partida enviada aos clientes (passa por cópia, via serialização).
 * A posição do tesouro só é preenchida quando a partida termina; antes disso vale -1.
 */
public class EstadoJogo implements Serializable {
    private static final long serialVersionUID = 1L;

    public final String status;          // "AGUARDANDO", "EM_ANDAMENTO" ou "FINALIZADA"
    public final String[][] dicas;       // null = casa ainda não revelada
    public final String[] nomes;         // nomes dos jogadores (null se ainda não entrou)
    public final int[] tentativas;       // jogadas feitas por cada jogador
    public final int turno;              // id de quem joga agora
    public final int vencedor;           // id do vencedor, ou -1 se não há
                                         // (a vaga nos vetores nomes/tentativas é id % 2)
    public final int tesouroLinha;       // -1 até o fim da partida
    public final int tesouroColuna;      // -1 até o fim da partida
    public final String mensagem;        // texto para exibir na tela

    public EstadoJogo(String status, String[][] dicas, String[] nomes, int[] tentativas,
                      int turno, int vencedor, int tesouroLinha, int tesouroColuna,
                      String mensagem) {
        this.status = status;
        this.dicas = dicas;
        this.nomes = nomes;
        this.tentativas = tentativas;
        this.turno = turno;
        this.vencedor = vencedor;
        this.tesouroLinha = tesouroLinha;
        this.tesouroColuna = tesouroColuna;
        this.mensagem = mensagem;
    }
}
