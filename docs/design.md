# Direção de design — Spike Score

Documento vivo: toda change que tocar UI deve manter coerência com esta
direção. Mudanças aqui exigem justificativa registrada na change.

## Referência

"Caderno de jogo": o sistema parece a súmula da partida e a faixa de
transmissão de TV — não um app SaaS genérico, não um painel LED. Cada
escolha visual responde à pergunta *"escolhido, ou default?"*.

## Paleta (cores codificam função, nunca decoram)

| Token | Hex | Função |
|---|---|---|
| `--paper` | `#F7F8FA` | fundo (papel frio — longe do cream `#F4F1EA` do cluster terracota) |
| `--surface` | `#FFFFFF` | cartões e bandas do placar |
| `--line` | `#DDE3EA` | divisórias |
| `--ink` | `#101828` | texto principal / time visitante |
| `--ink-dim` | `#4A5568` | texto secundário |
| `--ink-muted` | `#8A94A6` | texto desativado |
| `--blue` | `#0B5FFF` | primário: ações, código da galera, **time da casa** |
| `--blue-deep` | `#0047CC` | hover do primário |
| `--blue-wash` | `#EEF3FF` | fundo de estado ativo sutil |
| `--signal` | `#FFC800` | **só sinal**: ao vivo, saque, liderança no placar |
| `--danger` | `#D92D20` | erros |

Regra dura: amarelo nunca é cor de marca solta — é sempre "isso está
acontecendo agora". Azul é ação e casa; grafite é visitante.

## Tipografia

- **Barlow Condensed** (500–800): títulos, botões, numerais do placar,
  códigos. Caixa-alta com tracking é *voz de letreiro esportivo* e fica
  restrita a esses papéis.
- **Barlow** (400–700): todo texto corrido e **labels de formulário em
  caixa normal**.
- Numerais do placar: tabular-numerals, condensados, gigantes.
- Fontes proibidas (viraram tell de IA): Inter, Roboto, Space Grotesk,
  JetBrains Mono, Instrument Serif, Fraunces.

## Layout

- Container 720px, alinhamento à esquerda, sem hero centralizado.
- Divisórias por filetes e espaçamento; **não** aninhar cards em cards.
- Raio de borda único e pequeno: `--radius: 6px` (nem pill em tudo, nem
  radius zero broadsheet).
- Componentes de placar usam estrutura de "banda": cabeçalho com
  contexto, corpo com times × pontos, rodapé com sets.

## Tells de IA que evitamos (registrado com a pesquisa)

Fonte: skill `frontend-design` da Anthropic (clusters com hex),
skill `avoid-ai-design`, ensaio "The Next Default" e detector de
1.600 Show HNs (dark mode = 34,7% das páginas em 2026).

1. Near-black + um acento brilhante (cluster nomeado).
2. Cream `#F4F1EA` + serif + terracota (cluster nomeado).
3. Labels caixa-alta com tracking em tudo ("eyebrow labels").
4. Gradientes decorativos (especialmente roxo→azul), glassmorphism.
5. Cards arredondados aninhados com sombra 0.1.
6. Dark mode como escolha automática de "premium".
7. Ícones genéricos de biblioteca como sistema de ícone inteiro.

Atenção: a lista vira o próximo slop — ela é referência de auditoria,
não fonte de inspiração. Direção nova nasce do domínio, não da lista.

## Voz (pt-BR)

- Fala de gente, não de produto: "Leva dez segundos", "anota antes de
  sair daqui", "confere aí e tenta de novo".
- Termos do esporte: Mesa de controle / Arquibancada, "Partida no ar",
  Saque. Nunca "Dashboard", "Welcome", "Get started".
- Erros assumem a culpa pelo sistema, não pelo usuário.

## Decisões de mudança

| Data | Mudança | Por quê |
|---|---|---|
| 2026-11-29 | Navy neon → preto âmbar LED | 1ª iteração anti-slop; depois auditada como cluster "near-black + acento" |
| 2026-11-29 | Preto âmbar → claro caderno de jogo | Cluster near-black + labels caixa-alta são tells nomeados; dark mode domina 34,7% das páginas; claro azul-encabeçado é raro e codificado por função |

<!-- linha de teste do PR de validação do CI — removida ao fechar o PR -->
