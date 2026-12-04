# Caça ao Tesouro com Java RMI

Jogo multijogador para 2 pessoas, feito para a disciplina de Sistemas Distribuídos (UCSal, 2026.2).
Um servidor central guarda a partida, e cada jogador usa um cliente com interface gráfica (Java Swing).
A comunicação usa Java RMI.

Equipe: Edenilton Mota e Jade Morais.

## Regras

- A grade tem 5 x 5 casas. O servidor sorteia a casa do tesouro e só a revela no fim.
- Os 2 jogadores jogam em turnos alternados. Quem entrou primeiro começa.
- Na sua vez, clique em uma casa ainda não revelada. O servidor responde com uma dica, conforme a distância até o tesouro:
  - **quente** (vermelho): 1 ou 2 casas de distância
  - **morno** (laranja): 3 ou 4 casas de distância
  - **frio** (azul): 5 casas ou mais
- As casas reveladas aparecem para os dois jogadores, então dá para aproveitar as dicas do adversário.
- Vence quem achar o tesouro. Se um jogador fechar o jogo ou perder a conexão por mais de 5 segundos, o outro vence.

A distância é contada em linha reta pelas linhas e colunas, sem diagonal: `|linha − linha do tesouro| + |coluna − coluna do tesouro|`.

## Requisitos

- Java **JDK 21** (`java -version` e `javac -version` devem mostrar 21)
- Para jogar em duas máquinas: as duas precisam estar na mesma rede, por exemplo no mesmo Wi-Fi.

## Compilar

```
git clone https://github.com/EddHzz/cacatesouro.git
cd cacatesouro
javac -d bin *.java
```

## Jogar em um computador só (teste)

Abra 3 terminais na pasta `cacatesouro`:

```
java -cp bin JogoServidor        # terminal 1: servidor
java -cp bin ClienteSwing        # terminal 2: jogador 1
java -cp bin ClienteSwing        # terminal 3: jogador 2
```

Cada cliente pede um nome. A partida começa quando o segundo jogador entra.

## Janela ou texto muito pequenos

Em telas de alta resolução (principalmente no Linux), a janela e os textos do cliente podem ficar pequenos demais.
Para aumentar, inicie o cliente com a opção de escala:

```
java -Dsun.java2d.uiScale=2 -cp bin ClienteSwing
```

Se ficar grande demais, use `1.5` no lugar de `2`. Para jogar em duas máquinas, acrescente o IP do servidor no fim:

```
java -Dsun.java2d.uiScale=2 -cp bin ClienteSwing 192.168.0.10
```

## Jogar com outra pessoa (duas máquinas)

1. Na máquina que vai ser o **servidor**, descubra o IP na rede:
   - Linux: `ip addr` (procure algo como `192.168.x.x`)
   - Windows: `ipconfig` (campo "Endereço IPv4")

2. Libere as portas **1099** e **1100** (TCP) no firewall **só da máquina do servidor**. Os clientes não precisam liberar nada.
   - Linux (ufw):
     ```
     sudo ufw allow 1099:1100/tcp
     ```
     Se aparecer "ufw: command not found", o firewall não está ativo e este passo pode ser pulado.
   - Windows: abra o **PowerShell como administrador** e rode:
     ```
     New-NetFirewallRule -DisplayName "Caca ao Tesouro" -Direction Inbound -Protocol TCP -LocalPort 1099,1100 -Action Allow
     ```
     Se o Windows perguntar se o Java pode usar a rede, marque **Redes privadas** e clique em **Permitir acesso**.

3. Inicie o servidor informando esse IP:
   ```
   java -cp bin JogoServidor 192.168.0.10
   ```
4. Cada jogador, na própria máquina, inicia o cliente com o IP do servidor:
   ```
   java -cp bin ClienteSwing 192.168.0.10
   ```
   A máquina do servidor também pode abrir um cliente e jogar.

No fim da partida, a janela mostra o resultado e oferece **Jogar de novo**. Não é preciso reiniciar o servidor.

## Janela ou texto muito pequenos

Em telas de alta resolução (principalmente no Linux), a janela e os textos do cliente podem ficar pequenos demais.
Para aumentar, inicie o cliente com a opção de escala:

```
java -Dsun.java2d.uiScale=2 -cp bin ClienteSwing
```

Se ficar grande demais, use `1.5` no lugar de `2`. Para jogar em duas máquinas, basta acrescentar o IP do servidor no fim, como antes:

```
java -Dsun.java2d.uiScale=2 -cp bin ClienteSwing 192.168.0.10
```

## Como o jogo identifica cada jogador

Ao entrar, o cliente recebe uma **credencial**: um token aleatório (UUID) que só ele conhece e a sua vaga (0 ou 1).
Todas as jogadas levam o token, então um jogador não consegue jogar nem sair no lugar do outro.
A cada nova partida os tokens são trocados.

## Problemas comuns

| Mensagem | Causa provável | O que fazer |
|---|---|---|
| "Não foi possível conectar ao servidor" | Servidor desligado, IP errado ou porta 1099 bloqueada | Confira o IP, se o servidor está rodando e o firewall |
| O cliente conecta, mas trava ou dá erro ao jogar | Porta 1100 bloqueada ou servidor iniciado sem o IP | Libere a porta 1100 e inicie o servidor com o IP da rede |
| "A partida já tem dois jogadores" | Já há uma partida em andamento | Espere ela terminar |
| "Port already in use: 1099" | Já existe um servidor rodando | Feche o servidor anterior |
| Janela ou texto muito pequenos | Tela de alta resolução | Inicie o cliente com `-Dsun.java2d.uiScale=2` (veja acima) |

## Arquivos

| Arquivo | Papel |
|---|---|
| `JogoRemoto.java` | Interface remota (métodos que o cliente pode chamar) |
| `JogoServidor.java` | Servidor: estado da partida, regras, turnos e sincronização |
| `EstadoJogo.java` | Cópia do estado enviada ao cliente |
| `Credencial.java` | Token secreto (UUID) e vaga que o jogador recebe ao entrar |
| `*Exception.java` | Exceções do jogo |
| `ClienteSwing.java` | Cliente com interface gráfica |
| `TesteConcorrencia.java`, `TesteDesconexao.java` | Testes sem interface gráfica |

## Contribuindo

- Padrão de commits: [padrao-commit.md](padrao-commit.md)
- Para relatar um erro ou sugerir uma melhoria, abra uma *issue*: os modelos já aparecem ao clicar em **New issue**.
