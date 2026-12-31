# Trilha — desenho (aprovado em 2026-12-31)

## Intenção
"Eu quero só jogar os .zip nele e ele se vira para apresentar os áudios na ordem com um nome bonitinho",
numa trilha inspirada no Duolingo: cada ilha é um áudio, na ordem em que deve ser ouvido.

## Objetivos
- Importar um zip pelo botão "+", por "Abrir com" ou por "Compartilhar". Cada zip vira uma unidade.
- Trilha escura em zigue-zague, ilhas quadradas arredondadas, amarelas com ✓ quando feitas.
- Ciclo da ilha: 3 reproduções seguidas, tela "faça o bloquinho" (toque para continuar), 2 reproduções, concluída.
- Pausar; sair no meio e retomar do mesmo ponto. Toca com a tela apagada.
- Ilhas liberam em ordem; as feitas podem ser repetidas. A ordem é por unidade.
- Topo: ofensiva, dias estudados, ilhas feitas. Cartão da unidade com progresso e lixeira (com confirmação).

## Fora
Barra de abas, botões de idioma/tema, avatar e marca da referência, contas, servidor.

## Restrições
- Motorola edge 70 fusion. Java sem bibliotecas, como o DingDose; compila com `--offline`.
- Inglês por padrão, português em celular em português. Ícone no estilo dos apps Motorola do usuário.
- Áudios do Kumon nunca no repositório. Sem domínio, IP ou caminhos pessoais. Commit/push só com OK.

## Caminhos considerados
- **Nativo Android (escolhido):** toca com a tela apagada, recebe o zip direto, sem servidor.
- **Web/PWA:** serviria no iPhone, mas o áudio pode parar com a tela apagada e precisaria de hospedagem.

## Decisões minhas
- Áudios são copiados para o armazenamento privado do app; o zip original não é alterado.
- Nome `3A_001-005.mp3` → unidade "3A", ilha "001–005". Ordem natural por nome (2 antes de 10).
  Nome fora do padrão: usa o nome do arquivo sem extensão.
- Reimportar uma unidade de mesmo nome substitui os áudios e mantém o progresso.
- Repetir uma ilha feita não a desmarca. Ofensiva: dias seguidos com ao menos uma ilha concluída.
