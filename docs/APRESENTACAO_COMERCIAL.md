# BURG TEST — apresentação comercial

Documento para apresentar a aplicação a possíveis compradores, em especial donos de hamburguerias. O conteúdo descreve apenas o que está implementado no código. Não é proposta de resultados financeiros nem lista de recursos futuros.

---

## Em uma frase

O BURG TEST é um site de cardápio digital com carrinho, pedido registrado no sistema e envio da comanda pronta pelo WhatsApp da loja — mais um painel administrativo para operar o dia a dia.

O cliente monta o pedido no celular. A hamburgueria recebe a mensagem no WhatsApp que já usa e acompanha o mesmo pedido no painel, com status, pagamento informado e histórico exportável em Excel.

**O site não processa pagamentos.** PIX, dinheiro e cartão são apenas a forma que o cliente informa. Quem cobra e confirma o recebimento é a loja.

---

## Para quem é

Hamburguerias que querem sair do cardápio só no Instagram ou do pedido “manda no zap o que você quer” e passar a ter:

- um cardápio próprio, no celular;
- pedido organizado, com código, totais e endereço quando for entrega;
- controle de aberto/fechado sem depender de alguém responder no WhatsApp;
- um painel para a cozinha e o caixa acompanharem o que entrou.

Não é marketplace, não é app nas lojas e não substitui maquininha, PIX ou contador.

---

## O que o cliente vê

### Cardápio digital

- Categorias e produtos com nome, descrição, preço e foto (quando cadastrada).
- Produto esgotado aparece no cardápio, mas não entra no pedido.
- Adicionais por produto (bacon, queijo, molho etc.), com preço próprio.
- Observação no item, quando o cliente quiser detalhar o ponto ou a montagem.
- Promoções ativas visíveis no cardápio, com o valor mínimo da promoção quando existir.

### Carrinho e revisão

- Carrinho no próprio aparelho: o cliente ajusta quantidades antes de confirmar.
- Totais calculados pelo sistema: subtotal, desconto (se houver), frete e total.
- Entrega ou retirada, conforme a loja tiver ligado.
- Na entrega: rua, número, complemento, bairro e cidade.
- Na retirada: sem endereço.
- Pedido mínimo da loja, quando configurado: o servidor recusa pedido abaixo do valor.
- Frete fixo na entrega, definido pela loja.

### Pedido e WhatsApp

- Ao confirmar, o pedido é gravado no sistema com código do dia (quatro dígitos) e data.
- O site abre o WhatsApp com a mensagem pronta para o número da loja: cliente, telefone, tipo (entrega ou retirada), endereço, itens, extras, totais e forma de pagamento informada.
- Depois da confirmação, o cliente vê a página do pedido (código, data, status, totais e o texto da mensagem) e pode abrir o WhatsApp de novo.

Se a loja estiver fechada, o site não aceita pedido novo.

---

## O que o dono opera no painel

Acesso por e-mail e senha (login administrativo). Sem esse acesso, o painel não abre.

### Pedidos

- Lista de pedidos com atualização automática no painel.
- Som opcional quando entra pedido novo (o operador precisa ativar o som no navegador).
- Filtros por período, status, entrega/retirada e se o pagamento foi marcado como recebido.
- Andamento do pedido:
  - **Recebido → Em preparo → Pronto**
  - na entrega: **Saiu para entrega → Concluído**
  - na retirada: de **Pronto** para **Concluído**
  - **Cancelado** como ação à parte
- Marcar se o pagamento informado foi recebido (sim/não). Isso não cobra o cliente; só registra o caixa.

### Abertura e fechamento

- Interruptor manual: loja aberta ou fechada.
- Aberto: o site aceita pedidos.
- Fechado: o cliente vê o status e o sistema recusa pedido novo.
- O cardápio público consulta o status da loja de tempos em tempos, para não ficar “aberto” depois que o dono fechou.

O texto de horário (ex.: “terça a domingo, 18h–23h”) é informativo. Quem liga ou desliga o atendimento é o interruptor, não o relógio.

### Cardápio, produtos e disponibilidade

- Categorias: criar, editar, ordenar, ativar ou desativar.
- Produtos: nome, descrição, preço, categoria, ordem, foto e quais adicionais podem ir com aquele item.
- Disponibilidade rápida: disponível ou esgotado, sem apagar o cadastro.
- Adicionais: nome, preço, categoria, ativo/inativo e disponível/esgotado.

Não há controle de quantidade em estoque (não é “10 unidades no freezer”). O que existe é marcar o item como disponível ou esgotado.

### Descontos

- Promoção em percentual ou valor fixo.
- Sobre a compra inteira ou sobre uma categoria.
- Data de início e, se quiser, data de fim.
- Valor mínimo para a promoção valer.
- Liga e desliga sem apagar a regra.
- O sistema aplica **no máximo um** desconto: o que mais economiza para o cliente naquele pedido. Não há cupom digitável.

### Configurações da loja

- Nome, endereço, Instagram e WhatsApp da loja (número brasileiro).
- Liga ou desliga entrega e retirada.
- Taxa de entrega e pedido mínimo.
- Texto de horário de funcionamento.
- Troca de e-mail e senha do acesso administrativo.

### Dashboard

Indicadores só de pedidos **concluídos** no período escolhido (hoje, ontem, 7 dias, 30 dias, mês atual, mês anterior ou intervalo livre):

- quantidade de pedidos concluídos;
- valor recebido (concluídos marcados como pagos);
- ticket médio;
- gráfico de vendas por dia;
- produtos mais vendidos no período (pelo nome gravado no pedido).

### Histórico e relatório em Excel

- Prévia de quantos pedidos do período podem entrar no relatório (pedidos **concluídos** ou **cancelados**).
- Download de arquivo **Microsoft Excel `.xlsx`** (planilha de verdade, não planilha fingida).
- Duas abas: **Pedidos** (data, código, cliente, telefone, tipo, endereço, produtos, quantidades, extras, subtotal, desconto, frete, total, forma de pagamento, pago, status) e **Resumo** (período, totais e produtos mais vendidos).
- Se o filtro não achar pedido, o arquivo ainda abre: vem com cabeçalhos e o aviso de que não há registros.
- Depois de gerar o Excel, o painel permite apagar esse histórico do período — só com confirmação e só dos pedidos concluídos ou cancelados. Pedido ainda em andamento não entra nessa exclusão.

---

## Benefícios para a hamburgueria

Linguagem direta, sem promessa de faturamento.

**O pedido chega organizado.** Em vez de decifrar áudio e print, a loja recebe uma mensagem padrão e o mesmo pedido no painel.

**Menos “estamos abertos?”.** O interruptor de aberto/fechado vale no site. Loja fechada não gera pedido fantasma.

**Cardápio sob o seu controle.** Acabou o blend, esgota no painel. Mudou o preço, altera no cadastro. A foto e o adicional acompanham o produto.

**Promoção sem planilha paralela.** A regra fica no sistema e o total do pedido já sai com o desconto que couber.

**Caixa e cozinha no mesmo lugar.** Status do pedido, forma informada (PIX, dinheiro ou cartão) e marca de “pago” ficam no painel.

**Histórico para conferir depois.** O Excel serve para olhar o período, guardar cópia ou levar ao contador — sem inventar que o site substitui a escrituração.

**O cliente usa o que já tem.** Navegador e WhatsApp. Sem baixar aplicativo.

---

## Diferenciais (o que o código realmente faz)

- **Pedido no sistema e no WhatsApp.** O WhatsApp não substitui o cadastro: o pedido existe no painel mesmo se a conversa se perder.
- **Preço oficial no servidor.** O total não depende só da tela do cliente. O backend calcula itens, extras, desconto, frete e mínimo.
- **Um desconto, o melhor para aquele pedido.** Evita empilhar promoção em cima de promoção.
- **Excel de verdade.** Arquivo `.xlsx` que abre no Excel, no LibreOffice e no Google Planilhas.
- **Aberto/fechado de verdade.** Não é só um selo visual: a API recusa pedido com a loja fechada.
- **Código do pedido no dia.** Facilita chamar o cliente no balcão (“pedido 0042”).
- **Painel com som opcional.** Quem está na chapa não precisa ficar recarregando a página.

---

## O que o BURG TEST não é

Para conversa comercial sem mal-entendido:

- não cobra cartão, não gera PIX e não recebe dinheiro pelo site;
- não envia mensagem pelo WhatsApp Business API: abre o WhatsApp do cliente com o texto pronto;
- não controla estoque por quantidade;
- não abre e fecha sozinho pelo horário cadastrado;
- não é app nas lojas da Apple ou do Google;
- não é sistema fiscal, nota eletrônica nem conciliação bancária;
- não garante aumento de venda, ticket ou redução de custo.

---

## Texto curto para enviar a um possível cliente

Pode colar no WhatsApp ou no e-mail:

> Olá, [Nome].
>
> Queria te mostrar o BURG TEST: um site de cardápio para hamburgueria, feito para o cliente pedir pelo celular e a loja receber o pedido organizado no WhatsApp e no painel.
>
> O cliente escolhe o lanche, os adicionais e se é entrega ou retirada. Na hora de confirmar, o pedido é registrado no sistema e abre o WhatsApp da loja com a comanda pronta — itens, totais e dados do cliente. PIX, dinheiro ou cartão são só a forma informada: o site não processa pagamento.
>
> No painel você abre e fecha a loja, marca o que está esgotado, acompanha o andamento (recebido, preparo, pronto, saiu, concluído), registra se o valor foi recebido e baixa o histórico do período em Excel.
>
> Se fizer sentido para a [Nome da hamburgueria], combinamos um horário para eu te mostrar funcionando.

---

## Como apresentar ao vivo (roteiro de 10 minutos)

1. Abrir o cardápio no celular: categorias, um produto esgotado, um adicional.
2. Fechar a loja no painel e mostrar que o site para de aceitar pedido.
3. Abrir de novo, montar um pedido de entrega e confirmar: WhatsApp + código na tela.
4. No painel: som (se ativado), avançar status, marcar pago.
5. Ligar uma promoção simples e repetir um item no carrinho para ver o desconto no total.
6. Dashboard do dia e download do `.xlsx`.

---

*Documento gerado a partir do código do projeto BURG TEST. Qualquer recurso que não esteja nesta lista não deve ser prometido em conversa comercial.*
