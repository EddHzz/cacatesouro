import java.io.Serializable;

/**
 * Devolvida por entrarNaPartida(): identifica o jogador nas chamadas seguintes.
 * O token é um UUID aleatório e só o próprio jogador o conhece; a vaga (0 ou 1) é pública
 * e indica a posição do jogador nos vetores de EstadoJogo (nomes, tentativas, turno, vencedor).
 */
public class Credencial implements Serializable {
    private static final long serialVersionUID = 1L;

    public final String token;   // segredo do jogador: vai em jogar(), sair() e sinalDeVida()
    public final int vaga;       // 0 = primeiro a entrar (joga primeiro), 1 = segundo

    public Credencial(String token, int vaga) {
        this.token = token;
        this.vaga = vaga;
    }
}
