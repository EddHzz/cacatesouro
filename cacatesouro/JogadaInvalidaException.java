/** Lançada quando a jogada não é permitida: casa fora da grade, já revelada ou partida fora de andamento. */
public class JogadaInvalidaException extends Exception {
    public JogadaInvalidaException(String mensagem) {
        super(mensagem);
    }
}
