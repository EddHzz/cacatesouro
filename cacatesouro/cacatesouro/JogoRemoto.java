import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Interface remota do jogo. Os clientes só enxergam estes 5 métodos.
 * Todo método remoto precisa declarar RemoteException.
 */
public interface JogoRemoto extends Remote {

    /** Registra o jogador e devolve sua credencial (token secreto + vaga). Se a partida anterior terminou, começa uma nova. */
    Credencial entrarNaPartida(String nomeJogador) throws RemoteException, PartidaCheiaException;

    /** Joga na casa (linha, coluna); devolve "quente", "morno", "frio" ou "tesouro". */
    String jogar(String token, int linha, int coluna)
            throws RemoteException, ForaDoTurnoException, JogadaInvalidaException;

    /** Devolve uma cópia do estado atual da partida (usada no polling dos clientes). */
    EstadoJogo obterEstado() throws RemoteException;

    /** O jogador sai da partida; o adversário vence. */
    void sair(String token) throws RemoteException;

    /** Sinal de vida enviado pelo cliente a cada consulta; quem fica sem enviar perde por abandono. */
    void sinalDeVida(String token) throws RemoteException;
}
