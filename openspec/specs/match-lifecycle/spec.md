# match-lifecycle Specification

## Purpose

Gerencia o ciclo de vida de uma partida de voleibol: sua criação com os
identificadores de acesso dos dois papéis (administrador e espectador), a
consulta do estado nos dois papéis e as transições de status da partida.

## Requirements

### Requirement: Criação de partida com times e formato
O sistema SHALL permitir criar uma partida informando os nomes dos dois times
e o formato (melhor de 3 ou melhor de 5 sets), e MUST rejeitar nomes vazios ou
formato inválido.

#### Scenario: Criação bem-sucedida
- **WHEN** um administrador cria uma partida com nomes válidos de time A e
  time B e formato 3 ou 5
- **THEN** o sistema cria a partida com status `CREATED` e retorna o
  identificador da partida, o PIN de administrador e o código de espectador

#### Scenario: Nome de time ausente
- **WHEN** uma criação de partida é enviada sem o nome de um dos times
- **THEN** o sistema rejeita com erro de validação e não cria a partida

#### Scenario: Formato inválido
- **WHEN** uma criação de partida é enviada com formato diferente de 3 ou 5
- **THEN** o sistema rejeita com erro de validação e não cria a partida

### Requirement: Geração de PIN de administrador
O sistema SHALL gerar um PIN de administrador na criação da partida, retorná-lo
apenas nesse momento e exigi-lo em toda operação de controle da partida.

#### Scenario: PIN exibido na criação
- **WHEN** uma partida é criada
- **THEN** a resposta contém o PIN de administrador, que não é mais exposto
  pelo sistema em nenhuma outra operação

#### Scenario: Controle com PIN inválido
- **WHEN** uma operação de controle é chamada com PIN incorreto ou ausente
- **THEN** o sistema rejeita a operação sem alterar o estado da partida

### Requirement: Geração de código de espectador
O sistema SHALL gerar um código de espectador curto e único na criação da
partida, que permite acompanhar a partida sem autenticação.

#### Scenario: Código único gerado
- **WHEN** uma partida é criada e o código gerado já existe em outra partida
- **THEN** o sistema gera um novo código até obter um único antes de concluir
  a criação

#### Scenario: Código inexistente
- **WHEN** alguém consulta uma partida por código que não existe
- **THEN** o sistema responde que a partida não foi encontrada

### Requirement: Consulta de estado pelo administrador
O sistema SHALL permitir ao administrador consultar o estado completo de uma
partida informando identificador e PIN.

#### Scenario: Consulta com PIN válido
- **WHEN** o administrador consulta o estado informando identificador e PIN
  corretos
- **THEN** o sistema retorna o estado atual da partida

#### Scenario: Consulta com PIN inválido
- **WHEN** a consulta é feita com PIN incorreto
- **THEN** o sistema rejeita a consulta

### Requirement: Consulta de estado pelo espectador
O sistema SHALL permitir a qualquer pessoa com o código de espectador consultar
o estado atual da partida correspondente, sem exigir PIN.

#### Scenario: Acompanhamento por código
- **WHEN** um espectador consulta usando um código de espectador válido
- **THEN** o sistema retorna o estado atual da partida sem exigir autenticação

### Requirement: Listagem de partidas ativas
O sistema SHALL listar apenas as partidas com status `CREATED` ou `LIVE`,
ordenadas da mais recente para a mais antiga, e MUST NOT incluir PINs na
listagem.

#### Scenario: Lista contém apenas partidas ativas
- **WHEN** alguém solicita a listagem de partidas
- **THEN** o sistema retorna somente partidas `CREATED` ou `LIVE`, sem PIN,
  ordenadas da mais recente para a mais antiga

### Requirement: Início de partida
O sistema SHALL permitir que o administrador inicie uma partida com status
`CREATED`, transitando-a para `LIVE` e definindo o time A como sacador
inicial, e MUST rejeitar início em partida que não esteja `CREATED`.

#### Scenario: Início bem-sucedido
- **WHEN** o administrador inicia uma partida `CREATED` com PIN válido
- **THEN** a partida transita para `LIVE` com o time A como sacador inicial

#### Scenario: Partida já iniciada
- **WHEN** o administrador tenta iniciar uma partida que já está `LIVE`
- **THEN** o sistema rejeita a operação com conflito e mantém o estado atual

### Requirement: Sessão de controle por código e PIN
O sistema SHALL permitir ao administrador localizar uma partida para controle
informando código de espectador e PIN, retornando o estado completo da
partida, e MUST rejeitar PIN incorreto ou código inexistente.

#### Scenario: Sessão aberta com sucesso
- **WHEN** o administrador informa código de espectador válido e PIN correto
- **THEN** o sistema retorna o estado completo da partida correspondente

#### Scenario: PIN incorreto na sessão de controle
- **WHEN** o código existe mas o PIN está incorreto ou ausente
- **THEN** o sistema rejeita a sessão sem expor o estado da partida

#### Scenario: Código inexistente na sessão de controle
- **WHEN** o administrador informa código que não existe
- **THEN** o sistema responde que a partida não foi encontrada
