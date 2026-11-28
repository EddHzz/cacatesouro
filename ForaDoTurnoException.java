/** Lançada quando um jogador tenta jogar fora do seu turno. */
public class ForaDoTurnoException extends Exception {
    public ForaDoTurnoException(String mensagem) {
        super(mensagem);
    }
}
