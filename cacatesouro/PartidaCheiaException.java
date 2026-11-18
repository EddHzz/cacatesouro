/** Lançada quando um terceiro jogador tenta entrar numa partida que já tem 2. */
public class PartidaCheiaException extends Exception {
    public PartidaCheiaException(String mensagem) {
        super(mensagem);
    }
}
