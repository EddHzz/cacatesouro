# Padrão de commits

Cada commit descreve **uma** mudança, em português, no formato:

```
tipo: o que mudou
```

A primeira linha tem no máximo 50 caracteres, no imperativo ("adiciona", "corrige", e não "adicionado" ou "corrigindo").

## Tipos

| Tipo | Quando usar | Exemplo |
|---|---|---|
| `feat` | Nova funcionalidade do jogo | `feat: adiciona botão jogar de novo` |
| `fix` | Correção de erro | `fix: ignora token de partida antiga em sair` |
| `test` | Testes novos ou alterados | `test: adiciona cenário de abandono` |
| `docs` | README, relatório, comentários | `docs: explica como jogar em rede` |
| `refactor` | Reorganização sem mudar o comportamento | `refactor: extrai encerrarPorSaida` |
| `chore` | Configuração, .gitignore, scripts | `chore: ignora pasta bin` |

## Boas práticas

- Compile (`javac -d bin *.java`) antes de cada commit; não suba código que não compila.
- Não suba arquivos `.class` nem a pasta `bin/` (o `.gitignore` já cuida disso).
- Mudanças no servidor que afetem a interface remota (`JogoRemoto`) devem atualizar também o cliente, os testes e as Seções 3 e 4 do relatório.
