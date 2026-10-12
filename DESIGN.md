# Design System: PedeAí administrativo

Este documento descreve somente o painel administrativo. O cardápio público não segue estas regras.

## 1. Visual Theme & Atmosphere

Painel escuro de operação, denso o bastante para pedidos e cadastros, com respiro entre seções. A variação é baixa: páginas previsíveis, título à esquerda, ação principal em seguida. O movimento é curto e só comunica abertura, fechamento ou confirmação. Não há brilho, vidro, gradiente de fundo nem animação contínua.

Densidade de dashboard. Variância contida. Movimento em CSS, 180 ms.

## 2. Color Palette & Roles

Os tokens vivem em `.admin-app`, em `frontend/src/admin-ui.css`.

- **Fundo** (`#07080b`) — canvas da aplicação
- **Elevado** (`#0d0f14`) — barra superior e campos
- **Superfície** (`#13161d`) — cartões
- **Superfície 2** (`#1a1e27`) — botão secundário
- **Texto** (`#eef1f6`) — títulos e valores
- **Muted** (`#9aa3b2`) — apoio, grupos de menu, metadados
- **Borda** (`rgba(255, 255, 255, 0.08)`) — divisões
- **Borda forte** (`rgba(255, 255, 255, 0.14)`) — campos e botão secundário
- **Ação** (`#2563eb`, hover `#1d4ed8`) — um único azul para a ação principal, item ativo e foco
- **Sucesso** (`#34d399`) — confirmação e status concluído, sempre com texto
- **Atenção** (`#fbbf24`) — pendência, convite privado, loja suspensa, sempre com texto
- **Perigo** (`#f87171`) — erro, exclusão e suspensão; nunca é o botão azul

Não usar preto puro `#000`. Não usar verde para “Editar”. Não usar o azul principal para apagar ou suspender.

## 3. Typography Rules

- **Interface:** DM Sans, carregada só pela folha administrativa
- **Título de página:** 1.5 rem, peso 650, tracking -0.03em, `text-wrap: balance`
- **Título de seção:** 1.05 rem
- **Corpo:** 0.875–1 rem, linha curta dentro dos cartões
- **Rótulos de grupo:** 0.68 rem, maiúsculas, muted
- **Números de indicador e de pedido:** `tabular-nums`
- **Proibido no painel:** Bebas Neue, Inter e serifas. Bebas Neue permanece exclusiva do cardápio público

Há um título por página, dentro do conteúdo. O nome do painel na barra superior não é outro `h1`.

## 4. Component Stylings

- **Primário:** preenchimento azul, altura mínima 2.75 rem, raio 0.65 rem. Uma ação principal por bloco.
- **Secundário e fantasma:** superfície 2, borda forte. Consultar, cancelar, paginar.
- **Perigo:** fundo vermelho translúcido e texto claro. Excluir, suspender.
- **Sucesso:** fundo verde translúcido. Pagamento confirmado e mensagens já gravadas.
- **Campos:** fundo elevado, borda forte, rótulo acima. Erro no alerta abaixo do campo.
- **Cartões:** superfície com borda de 1 px, raio 0.75 rem, sem sombra. A sombra do token só aparece na ficha móvel do pedido.
- **Tabelas:** rolagem horizontal no contêiner, não na página. No celular, a lista da plataforma vira cartões.
- **Alertas:** erro, sucesso. Entram com 4 px e opacidade. O texto só aparece depois da resposta do backend.
- **Vazio e carregamento:** frase curta ou esqueleto da área. Carregamento não é um spinner genérico.
- **Menu:** grupos Operação, Cardápio e Loja. Item ativo em azul translúcido.
- **Interruptor da loja:** trilha horizontal, 52×28 px. O polegar desliza; o controle não vira círculo.

## 5. Layout Principles

Conteúdo até 72 rem, centralizado, com respiro lateral. A sidebar fixa começa em 900 px e tem cantos superiores e inferiores direitos. Abaixo disso, o conteúdo ocupa a largura e o menu vira gaveta. Formulários longos ficam em uma coluna de no máximo 36 rem. Não empilhar cartão dentro de cartão sem uma função nova.

## 6. Motion & Interaction

Padrão único: `--admin-duration: 180ms` e `--admin-ease: cubic-bezier(0.22, 0.8, 0.28, 1)`.

Animar só `transform`, `opacity`, cor e borda. O drawer desliza no eixo X e o fundo aparece em opacidade. A ficha do pedido no celular desliza no eixo Y. Alertas sobem 4 px. O botão pressionado desce 1 px. O polegar do interruptor usa 280 ms, um pouco mais longo para o trajeto continuar legível.

Abertura pendente do drawer é cancelada se o usuário fechar antes do fim. Elemento invisível fica com `pointer-events: none`. `prefers-reduced-motion` zera transição e animação.

Não há submenu, accordion, popover nem tooltip próprios. Filtros são selects e grupos de botões sempre visíveis. Confirmações irreversíveis aparecem no próprio bloco, não numa janela extra.

## 7. Responsive Behavior

Medidas de verificação: 320, 375, 430, 768, 1024, 1280 e 1440 px.

- Até 400 px o título da barra ocupa a primeira linha e as ações vão para a direita na linha de baixo
- Até 639 px a gaveta ocupa a largura toda
- De 640 a 899 px a gaveta tem até 20 rem e o restante é o fundo escuro
- A partir de 900 px a sidebar fica visível e o botão de menu some
- Alvo de toque mínimo: 2.75 rem, inclusive Editar, Excluir e o interruptor não entra nessa altura porque a trilha é o controle inteiro
- Sem rolagem horizontal da página. Tabela larga rola dentro de `.admin-table-wrap`

## 8. Accessibility

- Foco visível: anel azul de 3 px em `:focus-visible`, não no clique
- `color-scheme: dark` para campos e barra de rolagem nativos
- Primeiro Tab no painel oferece “Ir para o conteúdo”
- Gaveta é diálogo modal. Tab e Shift+Tab circulam nos controles dela. Escape, o fundo e a navegação fecham e devolvem o foco ao botão “Abrir menu”
- Ícones decorativos têm `aria-hidden`. Botões só de ícone têm nome acessível
- Status nunca depende só da cor: o texto diz Recebido, Pago, Ativa, Suspensa
- Não houve teste com leitor de tela até que isso seja registrado numa verificação

## 9. Anti-Patterns

- Não alterar o cardápio público: banner vermelho, chips amarelos, Bebas Neue, cartões, modal de adicionais, carrinho, checkout e WhatsApp
- Não criar seletor CSS fora de `.admin-app` para cor, tipo ou botão do painel
- Não usar gradiente de página, glassmorphism, sombra pesada, brilho ou animação decorativa
- Não usar emoji como ícone
- Não declarar sucesso antes da resposta do servidor
- Não mudar autenticação, permissões, preços, pedidos, banco ou migrations para acomodar o visual

## 10. Agent Prompt Guide

Ao criar uma tela administrativa, importe o shell existente, use as classes `section-title`, `card-surface`, `field-input`, `btn-primary`, `btn-secondary`, `admin-btn-danger` e `admin-alert`. Reutilize `--admin-duration`. Escreva em português brasileiro, frase direta, sem ponto de exclamação. Se a tela for pública, ignore este arquivo.
