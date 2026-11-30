# Spec Delta

## ADDED Requirements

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
