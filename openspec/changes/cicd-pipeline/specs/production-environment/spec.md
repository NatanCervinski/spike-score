# Spec Delta

## ADDED Requirements

### Requirement: Disponibilidade durante atualizações do backend
Atualizações da versão do backend em produção SHALL ocorrer sem janela de
indisponibilidade: em nenhum momento do deploy o sistema pode deixar de
responder às requisições de frontend e API.

#### Scenario: Deploy em andamento não derruba o sistema
- **WHEN** um deploy do backend está em andamento
- **THEN** requisições à URL pública continuam sendo respondidas com sucesso
  durante todo o processo
