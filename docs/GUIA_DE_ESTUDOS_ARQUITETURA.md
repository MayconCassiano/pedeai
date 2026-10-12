# BURG TEST — guia de estudos da arquitetura

Este texto é um caderno de estudo, não um manual de marketing. Ele descreve **somente o que existe neste repositório**. O objetivo é você conseguir:

1. explicar a arquitetura com as suas palavras;
2. acompanhar uma requisição do clique até o PostgreSQL;
3. achar a origem de um erro;
4. mudar o sistema sem quebrar o que já funciona.

**Como ler:** trate cada seção como uma aula. Primeiro o conceito, depois o arquivo real. Não tente decorar tudo de uma vez. No final há um plano de estudos com exercícios.

**O que este guia não faz:** não inventa pastas, não promete recursos futuros e não copia senhas, tokens ou chaves. Quando algo depende de configuração (variável de ambiente), isso está marcado como **configuração**. Quando algo não existe no código, está marcado como **não implementado**.

---

## Como o BURG TEST está organizado na sua cabeça

Imagine três pessoas:

| Papel | O que faz | Onde mora |
| --- | --- | --- |
| **Cliente** | Vê o cardápio, monta o carrinho, confirma o pedido | `frontend/` (páginas públicas) |
| **Garçom digital** | Recebe o pedido, calcula preço, grava no banco, monta o texto do WhatsApp | `backend/` (API Spring) |
| **Caderno da loja** | Guarda produtos, pedidos, descontos e o interruptor aberto/fechado | PostgreSQL (tabelas + Flyway) |

O navegador **nunca escreve no banco**. Ele só fala com a API. A API é a única que conhece as regras (loja fechada, produto esgotado, desconto, total).

Isso se chama **arquitetura cliente–servidor**. Alternativa comum: tudo em um único programa (por exemplo um site PHP que desenha HTML no servidor). Aqui o frontend é uma **SPA** (Single Page Application): o React desenha as telas no navegador e busca dados em JSON.

```mermaid
flowchart LR
  Cliente[Navegador React] -->|HTTP JSON / arquivo XLSX| API[Spring Boot :8080]
  API -->|JPA / SQL| PG[(PostgreSQL)]
  Cliente -->|wa.me com texto pronto| WhatsApp[WhatsApp do cliente]
  Admin[Painel /admin] -->|Bearer JWT| API
```

---

## 1. Visão geral

### 1.1 O que a aplicação faz (implementado)

O BURG TEST é o site de uma hamburgueria:

- o cliente vê cardápio, monta carrinho e envia um pedido;
- o pedido é **gravado no banco** e o navegador **abre o WhatsApp** com a comanda pronta;
- o dono entra em `/admin`, gerencia cardápio, abre/fecha a loja, acompanha status e exporta histórico em Excel `.xlsx`.

O site **não processa pagamento**. PIX, dinheiro e cartão são só a forma que o cliente informa.

### 1.2 As duas “portas” da API

Tudo passa por HTTP em caminhos que começam com `/api`.

| Prefixo | Quem usa | Precisa de senha? | Arquivo |
| --- | --- | --- | --- |
| `/api/public/**` | Cliente | Não | `backend/src/main/java/com/hamburgueria/web/PublicController.java` |
| `/api/auth/login` | Tela de login do admin | E-mail e senha | `backend/src/main/java/com/hamburgueria/web/AuthController.java` |
| `/api/admin/**` | Painel | Sim: JWT de administrador | `AdminController.java`, `AdminSalesController.java`, `AdminAccountController.java` |

Essa divisão está na classe `SecurityConfig` (`authorizeHttpRequests`). Qualquer outro caminho é recusado (`denyAll`).

### 1.3 Fluxo completo de um pedido

Conceito: o carrinho vive **no navegador** (`localStorage`). O pedido de verdade só existe **depois** que o backend grava a linha em `orders`.

```mermaid
sequenceDiagram
  participant U as Cliente
  participant FE as React
  participant API as Spring
  participant DB as PostgreSQL
  participant WA as WhatsApp

  U->>FE: Abre / (HomePage)
  FE->>API: GET /api/public/store
  FE->>API: GET /api/public/catalog
  API->>DB: store_settings, categories, products, extras, discounts
  DB-->>API: dados
  API-->>FE: JSON
  U->>FE: Adiciona item (localStorage hamburgueria.cart)
  FE->>API: POST /api/public/order-preview
  API-->>FE: subtotal, desconto, frete, total
  U->>FE: Confirma em /checkout
  FE->>API: POST /api/public/orders + Idempotency-Key
  API->>DB: INSERT orders, order_items, order_item_extras
  API-->>FE: código, data, status, whatsappUrl, message
  FE->>WA: window.open wa.me/?text=...
  FE->>U: navega para /pedido/{data}/{código}
```

Caminho no código, na ordem:

1. Usuário clica em confirmar — `frontend/src/pages/CheckoutPage.tsx`, função `onSubmit`.
2. Frontend chama `publicApi.createOrder` — `frontend/src/api.ts`.
3. `fetch` vai para `POST /api/public/orders` (em desenvolvimento, o Vite encaminha para `:8080`).
4. Filtro de limite de pedidos — `OrderRateLimitFilter` (máximo 20 por minuto por IP, configuração).
5. `PublicController.createOrder` lê o cabeçalho `Idempotency-Key`.
6. `OrderService.createFromPublicRequest` valida, calcula e grava.
7. `WhatsAppMessageBuilder` monta o texto; a URL `https://wa.me/...` é salva no pedido.
8. O JSON volta; `openWhatsAppIfSuccess` abre o WhatsApp — `frontend/src/whatsapp.ts`.
9. A tela `/pedido/:orderDate/:code` mostra o resumo — `OrderPage.tsx`.

**O que não acontece:** o servidor **não envia** mensagem pelo WhatsApp Business API. Ele só devolve uma URL. Quem abre o aplicativo é o navegador do cliente.

---

## 2. Tecnologias utilizadas

Estude a tecnologia pelo papel dela neste projeto, não pela moda.

### 2.1 Frontend (o que o cliente e o admin veem)

| Tecnologia | Versão no projeto | Para que serve aqui |
| --- | --- | --- |
| **React** | 18.3 | Componentes e telas (`HomePage`, `CheckoutPage`, painel admin) |
| **TypeScript** | 5.6 | Tipos (`frontend/src/types.ts`) para o compilador avisar erro de forma |
| **Vite** | 5.4 | Servidor de desenvolvimento na porta **5173** e build estático |
| **React Router** | 6.28 | Rotas em `frontend/src/App.tsx` |
| **Tailwind CSS** | 3.4 | Classes de estilo (`className="btn-primary"`). Config: `frontend/tailwind.config.js` |
| **Vitest** | 2.1 | Testes do frontend (`npm test`) |

Não há Redux, Zustand, axios nem biblioteca de UI tipo Material. Estado local (`useState`) + `localStorage` / `sessionStorage` + `fetch`.

**Por que React + Vite?** A tela muda sem recarregar a página inteira. O Vite só recompila o arquivo que você salvou. Alternativa: HTML gerado no servidor (Thymeleaf no Spring). Aqui o backend é só API.

**Por que TypeScript?** Pedido tem `fulfillmentType: "PICKUP" | "DELIVERY"`. Sem tipo, um `"entrega"` errado só estouraria em produção.

### 2.2 Backend (a API)

| Tecnologia | Versão / detalhe | Para que serve aqui |
| --- | --- | --- |
| **Java** | 21 | Linguagem do servidor |
| **Spring Boot** | 3.3.5 | Sobe o servidor HTTP, liga as peças |
| **Spring Web** | starter-web | Controllers REST |
| **Spring Security** | starter-security | Quem pode acessar o quê |
| **JWT (jjwt)** | 0.12.6 | Token do admin depois do login |
| **Spring Data JPA / Hibernate** | starter-data-jpa | Objetos Java ↔ tabelas |
| **Bean Validation** | starter-validation | `@Valid` nos DTOs |
| **PostgreSQL** | driver + Docker `postgres:16-alpine` | Banco oficial do projeto |
| **Flyway** | flyway-core + flyway-database-postgresql | Histórico de SQL (`V1` … `V12`) |
| **Apache POI** | poi-ooxml 5.3.0 | Gera Excel `.xlsx` de verdade |
| **Testcontainers** | 1.21.3 | Sobe PostgreSQL de verdade nos testes `*IT` |

**Por que Spring Boot?** Um projeto Java “na mão” exigiria configurar servidor, JSON e segurança. O Boot traz isso pronto. Alternativa no mesmo estilo: Quarkus. Alternativa mais simples: Node/Express — não é o que este repo usa.

**Por que JPA em vez de SQL solto em tudo?** A maioria das regras usa entidades (`Order`, `Product`). Consultas pesadas do dashboard usam `@Query` em `OrderRepository`. Os dois estilos convivem.

**Por que Flyway e `ddl-auto: validate`?** O Hibernate **não cria** tabela sozinho em produção. Quem muda o banco é o SQL versionado. Se a entidade e a tabela não baterem, a API **nem sobe**. Isso evita “funcionou na minha máquina” com schema diferente.

### 2.3 Infraestrutura e serviços externos (só o que o repo prevê)

| Peça | Onde aparece | Papel |
| --- | --- | --- |
| **Docker Compose** | `docker-compose.yml` | Sobe Postgres + backend + frontend juntos no computador |
| **Dockerfiles** | `backend/Dockerfile`, `frontend/Dockerfile` | Imagem do JAR (Java 21) e do site (Nginx) |
| **Nginx** | `frontend/nginx.conf` | Serve o React e encaminha `/api/` para o backend |
| **Supabase Storage** | `ImageStorageService`, `SupabaseRemoteImageStore`, `.env.example` | **Opcional:** fotos dos produtos na nuvem |
| **Vercel (frontend)** | `frontend/vercel.json` | Rewrite para SPA (`index.html`) |
| **Render (mencionado em comentários)** | `.env.example` | **Configuração de deploy**, não é código Java |

**Não implementado neste repo:** gateway de pagamento, WhatsApp Business API, Redis, fila (Rabbit/Kafka), Elasticsearch, app nativo, múltiplas lojas.

---

## 3. Estrutura de pastas e arquivos

### 3.1 Raiz do repositório

```
burg-test-1.0/
├── backend/                 API Java
├── frontend/                Site React
├── docs/                    Este guia e a apresentação comercial
├── docker-compose.yml       Como os 3 containers se falam
└── .env.example             Nomes das variáveis (sem segredos reais)
```

### 3.2 Backend — pacote `com.hamburgueria`

Pense em camadas. Uma requisição desce e sobe:

```
web (controller + DTO)
    → service (regra)
        → repository (SQL / JPA)
            → domain (entidade = tabela)
```

| Pasta | Função | Exemplos reais |
| --- | --- | --- |
| `web/` | Recebe HTTP, devolve JSON | `PublicController`, `AdminController` |
| `web/dto/` | Formato do JSON (não é a tabela) | `PublicCreateOrderRequest`, `CatalogDtos` |
| `web/ratelimit/` | Limite de tentativas | `OrderRateLimitFilter`, `LoginRateLimitFilter` |
| `service/` | Regras de negócio | `OrderService`, `DiscountCalculator` |
| `repository/` | Acesso ao banco | `OrderRepository`, `ProductRepository` |
| `domain/` | Entidades e enums | `Order`, `Product`, `OrderStatus` |
| `security/` | Login, JWT, admin inicial | `JwtService`, `JwtAuthFilter`, `AdminBootstrap` |
| `config/` | Como o Spring liga as peças | `SecurityConfig`, `ClockConfig` |
| `validation/` | E-mail do admin | `AdminEmail`, `EmailAddresses` |
| `resources/db/migration/` | SQL do Flyway | `V1__init.sql` … `V12__store_is_open.sql` |
| `resources/application.yml` | Configuração da API | banco, JWT, CORS, uploads |

**Conceito — DTO vs entidade:** o cliente manda `{ "productId": 1, "quantity": 2 }`. Isso é DTO (`PublicCreateOrderRequest.Item`). No banco, vira `OrderItem` com **nome e preço copiados** na hora. Se o dono mudar o preço depois, o pedido antigo não muda. Isso se chama **snapshot**.

### 3.3 Frontend — `frontend/src`

| Pasta / arquivo | Função |
| --- | --- |
| `main.tsx` | Liga React + `BrowserRouter` + CSS |
| `App.tsx` | Mapa de rotas |
| `pages/` | Telas inteiras (`HomePage`, `CheckoutPage`, `OrderPage`) |
| `pages/admin/` | Painel (login, pedidos, produtos, etc.) |
| `components/` | Pedacinhos reutilizáveis (`CustomerHeader`, `ProductImage`) |
| `api.ts` | Único lugar do `fetch` para a API |
| `cart.ts` | Lê/grava o carrinho no `localStorage` |
| `types.ts` | Tipos TypeScript do cardápio, loja, pedido |
| `*.ts` sem página | Regras de tela (desconto, telefone, período, WhatsApp) |
| `*.test.ts` | Testes Vitest daquela regra |

**Conceito — página vs componente vs módulo de regra:** `HomePage.tsx` é a tela. `CategoryCarousel.tsx` só desenha a lista. `publicDiscounts.ts` calcula se a promoção já liberou — **sem desenhar HTML**. Separar regra de tela facilita o teste (`publicDiscounts.test.ts`).

---

## 4. Frontend

### 4.1 Como a aplicação “nasce” no navegador

`frontend/src/main.tsx`:

```tsx
ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </React.StrictMode>
);
```

Conceito: o HTML quase vazio (`index.html`) tem uma `div#root`. O React **pinta** as telas ali. O `BrowserRouter` lê a URL (`/`, `/checkout`, `/admin`).

### 4.2 Rotas reais (`App.tsx`)

| URL | Tela | Observação |
| --- | --- | --- |
| `/` | `HomePage` | Cardápio + carrinho |
| `/carrinho` | redireciona para `/checkout` | Não existe página separada de carrinho |
| `/checkout` | `CheckoutPage` | Revisão e envio |
| `/pedido/:orderDate/:code` | `OrderPage` | Confirmação pública |
| `/admin/login` | `AdminLogin` | Sem JWT |
| `/admin` e filhas | `AdminLayout` + páginas | Se não houver token, manda para o login |

As páginas admin são `lazy()`: o JavaScript delas só baixa quando alguém entra no painel. Isso deixa o cardápio do cliente mais leve.

### 4.3 Estado: onde cada coisa mora

Não existe um “store” global da aplicação. Cada coisa tem um lugar:

| Dado | Onde | Arquivo |
| --- | --- | --- |
| Itens do carrinho | `localStorage` chave `hamburgueria.cart` | `cart.ts` (`loadCart`, `saveCart`, `clearCart`) |
| Rascunho do checkout (nome, telefone…) | storage do checkout | `checkoutDraft.ts` |
| Tentativa de envio (idempotência) | storage da tentativa | `checkoutAttempt.ts` |
| JWT do admin | `sessionStorage` chave `hamburgueria.admin.token` | `api.ts` (`getToken` / `setToken`) |
| Som de pedido novo | preferência local | `orderSound.ts` |
| Totais oficiais | estado React preenchido pela API | `useServerOrderTotals.ts` |

**Por que o carrinho não vai para o banco?** O cliente ainda não confirmou. Se ele fechar a aba e voltar, o `localStorage` ainda tem os itens. Só o `POST /api/public/orders` cria o pedido.

**Por que o token do admin está no `sessionStorage` e não no `localStorage`?** Ao fechar a aba, o token some. É uma escolha de segurança deste projeto (implementada), não um padrão universal.

### 4.4 Chamadas à API

Arquivo único: `frontend/src/api.ts`.

Conceitos envolvidos:

- `VITE_API_URL`: se estiver vazio, o `fetch` usa caminho relativo (`/api/...`). No Vite, `vite.config.ts` **proxy** `/api` → `http://localhost:8080`. Em produção na Vercel, essa variável costuma apontar para a URL da API (configuração de build).
- `buildApiHeaders`: só coloca `Authorization: Bearer ...` em caminhos `/api/admin/**`. Pedido público **não** manda JWT.
- `Idempotency-Key`: só no `createOrder`, para um duplo clique não criar dois pedidos.
- Erro: o backend manda `{ "message": "..." }`; `parseError` transforma isso em `Error` que a tela mostra.

Objetos prontos:

- `publicApi` — loja, catálogo, preview, criar pedido, buscar pedido;
- `authApi.login` — recebe `{ token }`;
- `adminApi` — todo o painel, inclusive `historyExport` que baixa **bytes** (não JSON).

### 4.5 Cardápio e carrinho (`HomePage.tsx`)

Fluxo:

1. `useEffect` chama `publicApi.store()` e `publicApi.catalog()` (tenta até 5 vezes se a API ainda estiver acordando).
2. `usePublicStoreRefresh` pergunta de novo a cada 30 segundos se a loja continua aberta (`storeOpen.ts`).
3. `canAddProductToCart` (`catalogAvailability.ts`) só deixa adicionar se o produto está `available` **e** a loja está aberta.
4. Ao adicionar, `saveCart` grava no `localStorage`.
5. `useServerOrderTotals` manda o carrinho para `POST /api/public/order-preview` e junta com o cálculo local (`orderPreview.ts` + `publicDiscounts.ts`).

**Por que calcular no frontend e no backend?** A tela precisa responder na hora (mínimo da promoção, total). O backend é a **autoridade**: na hora de gravar, ele recalcula. Se os dois divergirem, o valor que vale é o do servidor.

### 4.6 Checkout (`CheckoutPage.tsx`)

Ação do usuário → código:

1. Preenche nome, celular brasileiro, entrega/retirada, pagamento, endereço.
2. `onSubmit` abre uma aba vazia (`window.open`) para o WhatsApp não ser bloqueado.
3. Monta o JSON e chama `publicApi.createOrder(body, key)`.
4. Se der certo: limpa carrinho e rascunho, guarda o pedido no `sessionStorage`, abre o WhatsApp, navega para `/pedido/...`.
5. Se der errado: fecha a aba do WhatsApp e mostra a mensagem (loja fechada, mínimo, produto esgotado, etc.).

A própria tela avisa: *“A forma de pagamento é só uma informação para a hamburgueria. O site não processa pagamentos.”*

### 4.7 Painel admin (visão do frontend)

`AdminLayout.tsx` protege as rotas: sem `getToken()`, vai para `/admin/login`.

`AdminOrderMonitor.tsx` pergunta `adminApi.orders()` em intervalo e, se aparecer ID novo, toca o som (se o operador tiver ativado — o navegador bloqueia som automático).

`AdminOrders.tsx` avança status, marca pago e exporta o `.xlsx` (`downloadBlob` + `xlsxBlobFromResponse`).

---

## 5. Backend

### 5.1 O que é uma requisição Spring

Conceito: o navegador manda HTTP. O Spring escolhe o **método + caminho**, converte JSON em objeto Java, chama o service, devolve JSON.

Exemplo real — criar pedido:

```
CheckoutPage.onSubmit
  → fetch POST /api/public/orders
    → filtros (rate limit, JWT se houvesse — aqui não há)
      → PublicController.createOrder
        → OrderService.createFromPublicRequest
          → repositórios / PostgreSQL
        ← PublicOrderResponse
      ← JSON
  ← { orderCode, orderDate, status, total, whatsappUrl, message }
```

Trecho do controller (`PublicController.java`):

```java
@PostMapping("/orders")
public PublicOrderResponse createOrder(
        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
        @Valid @RequestBody PublicCreateOrderRequest request) {
    return orderService.createFromPublicRequest(idempotencyKey, request);
}
```

`@Valid` dispara as anotações do DTO (campos obrigatórios). Se falhar, `GlobalExceptionHandler.handleValidation` devolve HTTP 400 com `message`.

### 5.2 Camadas, com analogia de restaurante

| Camada | Analogia | Neste projeto |
| --- | --- | --- |
| Controller | Balcão: anota o pedido | `PublicController`, `AdminController` |
| Service | Cozinha: decide se pode fazer | `OrderService`, `DiscountService` |
| Repository | Despensa: busca e guarda | `OrderRepository` |
| Domain | O prato em si | `Order`, `Product` |
| Exception handler | Gerente que padroniza o “desculpe” | `GlobalExceptionHandler` |

**Não coloque regra de preço no controller.** Se amanhã existir outro canal (por exemplo um teste), o service continua valendo.

### 5.3 `OrderService` — o coração do pedido

Arquivo: `backend/src/main/java/com/hamburgueria/service/OrderService.java`.

Métodos que você precisa saber explicar:

| Método | O que faz |
| --- | --- |
| `createFromPublicRequest` | Idempotência + cria o pedido |
| `createOwned` (privado, chamado depois do lock) | Valida loja, itens, mínimo, grava snapshot |
| `preview` | Mesas contas **sem** gravar |
| `updateStatus` | Troca status só se a transição for permitida |
| `updatePaymentPaid` | Marca pago / não pago |
| `getByPublicCodeAndDate` | Busca pública por data + código `0001`–`9999` |

Idempotência, em português simples: o cliente aperta “Enviar” duas vezes (rede lenta). A mesma `Idempotency-Key` faz o segundo request **devolver o mesmo pedido**, não criar outro. Isso usa a tabela `order_idempotency_keys` e `NativeLockRepository.insertIdempotencyKey`.

### 5.4 Exceções

`ApiException` carrega um status HTTP e uma mensagem em português (`409` loja fechada, `400` dados inválidos, `404` não encontrado).

`GlobalExceptionHandler` (`@RestControllerAdvice`) transforma:

- `ApiException` → JSON `{ message, details }`;
- senha errada → `401 Credenciais inválidas`;
- validação Bean Validation → `400`;
- imagem > 8 MB → `400`;
- qualquer outra Exception → `500 Erro interno` (não vaza stack trace para o cliente).

Quando a tela mostra “Estamos fechados no momento”, essa string veio do backend (`StoreSettingsService.CLOSED_MESSAGE`), não foi inventada no React.

### 5.5 Outros services úteis

| Classe | Papel |
| --- | --- |
| `PublicCatalogService.catalog()` | Monta o JSON do cardápio + descontos atuais |
| `CatalogAdminService` | CRUD de categoria, produto, extra, foto, disponibilidade |
| `DiscountService` + `DiscountCalculator` | Escolhe **no máximo um** desconto (maior economia; empate: menor id) |
| `StoreSettingsService` | Dados da loja + `setOpen` |
| `SalesDashboardService` | Totais de pedidos **concluídos** |
| `SalesHistoryService` | Preview, export XLSX, exclusão confirmada |
| `PoiOrderReportWriter` | Escreve o `.xlsx` com Apache POI |
| `ImageStorageService` | JPEG/PNG/WebP até 8 MB; disco local ou Supabase |
| `OrderCleanupService` | Apaga pedidos antigos no horário configurado |
| `AuthService.login` | Confere senha com BCrypt e emite JWT |
| `AdminAccountService` | Troca e-mail/senha (aumenta `tokenVersion`, invalida JWT antigo) |
| `WhatsAppMessageBuilder` | Texto da comanda + URL `wa.me` |
| `WhatsAppE164` | Normaliza telefone brasileiro |

### 5.6 Relógio e fuso

`ClockConfig` + `app.timezone=America/Sao_Paulo`. A data do pedido (`order_date`) e o “hoje” do desconto usam esse fuso, não UTC “cru”. Nos testes, `AdjustableClock` congela o relógio (`SalesDashboardIT`).

---

## 6. Banco de dados

### 6.1 Conceitos antes das tabelas

- **Tabela:** planilha com nome (`orders`).
- **Linha:** um pedido, um produto.
- **Chave primária (`id`):** identidade única, quase sempre `BIGSERIAL`.
- **Chave estrangeira:** `products.category_id` aponta para `categories.id`.
- **Integridade:** o banco recusa produto sem categoria. `ON DELETE CASCADE` em `order_items` apaga os itens se o pedido for apagado.
- **Migration Flyway:** arquivo `Vnúmero__nome.sql`. Roda **uma vez**, na ordem. Nunca edite uma migration já aplicada em produção; crie a próxima.

Hibernate está em `validate`: ele só confere se a entidade combina com a tabela.

### 6.2 Mapa das tabelas atuais (depois de V1–V12)

```mermaid
erDiagram
  categories ||--o{ products : contem
  categories ||--o{ extras : classifica
  products ||--o{ product_extras : permite
  extras ||--o{ product_extras : ligado
  discounts ||--o{ discount_categories : aplica
  categories ||--o{ discount_categories : alvo
  orders ||--o{ order_items : contem
  order_items ||--o{ order_item_extras : contem
  orders ||--o| order_idempotency_keys : replay
  order_daily_sequence ||--o{ orders : numeracao_do_dia
  users ||--o| users : admin
  store_settings ||--o| store_settings : uma_loja
```

| Tabela | Para que serve |
| --- | --- |
| `users` | Um admin (e-mail, hash BCrypt, `role`, `enabled`, `token_version`) |
| `store_settings` | Nome, WhatsApp, endereço, entrega/retirada, frete, mínimo, horário (texto), Instagram, `is_open` |
| `categories` | Agrupa produtos |
| `products` | Item do cardápio (preço, foto, `available`) |
| `extras` | Adicional com preço, categoria, `available`, `active` |
| `product_extras` | Quais extras aquele produto aceita |
| `discounts` + `discount_categories` | Regras de promoção |
| `orders` | Cabeçalho do pedido + totais + WhatsApp + `payment_paid` |
| `order_items` | Snapshot do produto (nome, preço, qtd, observação) |
| `order_item_extras` | Snapshot do adicional |
| `order_daily_sequence` | Último número do dia (0001–9999) |
| `order_idempotency_keys` | Impede pedido duplicado na mesma chave |
| `flyway_schema_history` | Criada pelo Flyway (controle interno) |

### 6.3 Migrations, em ordem de história do projeto

| Arquivo | O que entrou |
| --- | --- |
| `V1__init.sql` | Núcleo: users, loja, cardápio, pedidos. Ainda tinha colunas de estoque por quantidade |
| `V2__public_code_four_digits.sql` | Código diário + `order_date` + unicidade `(public_code, order_date)` |
| `V3__order_payment_paid.sql` | Coluna `payment_paid` |
| `V4__fix_recebido_stock_flags.sql` | Ajuste antigo de flags de estoque (histórico) |
| `V5__availability_only.sql` | **Remove** estoque por quantidade. Fica só `available` |
| `V6__store_instagram.sql` | URL do Instagram |
| `V7` / `V8` | Telefones no padrão Brasil E.164 |
| `V9__extra_category.sql` | Extra passa a ter `category_id` |
| `V10__user_security.sql` | `enabled` e `token_version` |
| `V11__discounts.sql` | Descontos + snapshot `discount_name` / `discount_amount` no pedido |
| `V12__store_is_open.sql` | Interruptor `is_open` |

**Lição:** o V1 ainda fala em `stock_qty`. Isso **não é** o modelo atual. Sempre leia a última migration daquela ideia (aqui, V5).

### 6.4 Integridade que o código reforça

Além do SQL:

- pedido de entrega exige endereço (`OrderService`);
- extra só se `isExtraAllowed` para aquele produto;
- produto esgotado não fecha pedido (`collectUnavailableProducts`);
- código público é `\d{4}`;
- valores em `NUMERIC(12,2)` / `BigDecimal` com 2 casas.

---

## 7. Regras de negócio

Anote esta frase: **o frontend sugere; o backend decide.**

### 7.1 Preços

1. Preço vigente vem de `products.price` e `extras.price` no momento do pedido.
2. Subtotal = soma (preço × quantidade) de itens e extras.
3. Desconto (se houver) é escolhido por `DiscountCalculator.choose`.
4. Frete = `store_settings.delivery_fee` só em `DELIVERY`.
5. Total = subtotal − desconto + frete.
6. Nome e preço são **copiados** para `order_items` / `order_item_extras`.

O dashboard de “produtos mais vendidos” usa o **nome histórico** do item, não o nome atual do cadastro (`SalesDashboardIT` testa isso).

### 7.2 “Estoque”

**Implementado:** boolean `available` no produto e no extra. Tela admin: `AdminAvailability.tsx` (disponível / esgotado).

**Não implementado:** quantidade (10 unidades, baixa automática). Isso existiu no V1 e foi removido no V5.

`canAddProductToCart` impede clicar. `OrderService` impede gravar se o produto estiver indisponível.

### 7.3 Carrinho

Só frontend. Sem tabela `cart`. Sem usuário logado no lado do cliente.

### 7.4 Criação do pedido (`createOwned`)

Ordem mental para debugar “por que deu erro?”:

1. Telefone do cliente válido (`WhatsAppE164.requireCustomerPhone`).
2. Loja aberta (`settings.isOpen()`), senão `409`.
3. Produtos e extras existem.
4. Entrega/retirada está ligada na loja.
5. Endereço se for entrega.
6. Extra permitido naquele produto.
7. Nenhum produto esgotado.
8. Subtotal ≥ pedido mínimo da loja (se configurado > 0).
9. Desconto do dia (fuso São Paulo).
10. Número do dia (lock em `order_daily_sequence`).
11. Status inicial: `RECEBIDO`.
12. Texto e URL do WhatsApp gravados no próprio pedido.

### 7.5 Status e cancelamento

Mapa em `OrderService.ALLOWED_TRANSITIONS` (o frontend em `AdminOrders.tsx` **espelha**, mas o backend é a lei):

```
RECEBIDO → EM_PREPARO ou CANCELADO
EM_PREPARO → PRONTO ou CANCELADO
PRONTO → SAIU_ENTREGA (só entrega) ou CONCLUIDO (só retirada) ou CANCELADO
SAIU_ENTREGA → CONCLUIDO ou CANCELADO
CONCLUIDO e CANCELADO → ninguém sai daqui
```

Cancelar (`cancelLocked`) só muda o status para `CANCELADO`. Não há estorno de pagamento (não existe pagamento no site) nem devolução de estoque (não existe quantidade).

### 7.6 Abertura da loja

- Campo `store_settings.is_open`.
- Admin: `PATCH /api/admin/settings/open`.
- Público: `GET /api/public/store` inclui `open`.
- Texto `hours_text` é **informativo**. O relógio **não** abre a loja sozinho.

### 7.7 WhatsApp

1. `WhatsAppMessageBuilder.buildMessage` monta o texto (cliente, itens, totais, forma).
2. `buildUrl` gera `https://wa.me/{digitos}?text={mensagem}`.
3. Frontend abre essa URL se o HTTP do create foi 2xx.

**Não é** envio automático pelo servidor.

### 7.8 Descontos

- Tipo: `PERCENT` ou `FIXED`.
- Alcance: `ORDER` (compra) ou `CATEGORY` (uma categoria).
- Mínimo da promoção usa o valor **elegível**, não o carrinho inteiro necessariamente.
- Sem cupom digitável.
- No máximo **uma** regra aplicada.

### 7.9 Dashboard, relatório e limpeza

- Dashboard: só `CONCLUIDO`. “Valor recebido” = concluído **e** `payment_paid = true`.
- Exportação: pedidos `CONCLUIDO` ou `CANCELADO` no período; XLSX com abas Pedidos e Resumo.
- Exclusão de histórico: exige `confirm=true` e só depois de o fluxo do painel gerar o Excel.
- Limpeza automática: `OrderCleanupService` apaga pedidos com `created_at` mais antigo que `ORDER_RETENTION_DAYS` (padrão **7**, configuração). Critério é `created_at`, não `order_date`.

---

## 8. Segurança

### 8.1 Conceitos

- **Autenticação:** “você é o admin?” (login + JWT).
- **Autorização:** “este token pode chamar `/api/admin`?” (role `ADMIN`).
- **CORS:** o navegador só deixa um site (Vercel, localhost:5173) chamar outra origem (API) se a API listar essa origem.
- **Stateless:** o servidor **não** guarda sessão de login em memória. Cada request admin traz o token.

### 8.2 Login

1. `POST /api/auth/login` com e-mail e senha — `AuthController` → `AuthService.login`.
2. Senha conferida com **BCrypt** (`PasswordEncoder` em `SecurityConfig`).
3. Sempre compara um hash (até se o e-mail não existe), para não vazar “usuário não existe” por tempo de resposta.
4. JWT: assunto = e-mail, claims `role` e `tokenVersion`, validade padrão 1 hora (`JWT_EXPIRATION_MS`, configuração).
5. Frontend guarda em `sessionStorage`.

O primeiro admin nasce em `AdminBootstrap`: se a tabela `users` está vazia, cria um usuário com `ADMIN_EMAIL` e `ADMIN_PASSWORD` do ambiente. Se já existe usuário, **não** regrava a senha.

### 8.3 JWT em cada request admin

`JwtAuthFilter`:

1. Lê `Authorization: Bearer ...`.
2. Se não tiver, segue em frente (rotas públicas continuam públicas).
3. Se tiver: valida assinatura, busca o usuário, confere `enabled`, `role == ADMIN` e `tokenVersion`.
4. Coloca `ROLE_ADMIN` no contexto do Spring.
5. `SecurityConfig` exige `hasRole("ADMIN")` em `/api/admin/**`.

Se você trocar a senha, `tokenVersion` sobe e o token antigo morre.

### 8.4 O que é público de propósito

- Cardápio, loja, preview, criar pedido, consultar pedido por data+código, imagens `/api/public/images/{filename}`.
- Quem souber a URL `/pedido/2026-10-04/0042` vê o resumo público daquele código. Não há login de cliente. Isso é o desenho atual (implementado), não um “portal do cliente” completo.

### 8.5 Outras proteções implementadas

| Proteção | Onde |
| --- | --- |
| CORS com origens da variável `CORS_ORIGINS` | `SecurityConfig` |
| Cabeçalhos permitidos: `Authorization`, `Content-Type`, `Accept`, `Idempotency-Key` | idem |
| CSRF desligado | API stateless com JWT; não há cookie de sessão de formulário |
| Limite de login (5 tentativas / 15 min, configuração) | `LoginRateLimitFilter` |
| Limite de pedidos (20/min por IP, configuração) | `OrderRateLimitFilter` |
| Upload só jpeg/png/webp, máx. 8 MB | `ImageStorageService` + Spring multipart |
| HSTS opcional | `HSTS_ENABLED` |
| Headers (CSP, referrer, permissions) | `SecurityConfig` e `frontend/nginx.conf` |
| Chave JWT mínima 32 caracteres, sem default fraco | `JwtService.requireSecureSecret` |

### 8.6 Dados sensíveis — o que você deve proteger

Estão **só no ambiente**, nunca no frontend:

- `JWT_SECRET`
- `ADMIN_PASSWORD` (só na criação inicial)
- `SPRING_DATASOURCE_PASSWORD`
- `SUPABASE_SERVICE_ROLE_KEY` (se usar fotos remotas)

O arquivo `.env.example` mostra **nomes**. Não commite `.env` com valores reais. Este guia não reproduz senhas de teste nem de produção.

---

## 9. Infraestrutura e deploy

### 9.1 Três jeitos de rodar (os dois primeiros estão no repo)

**A) Desenvolvimento (o mais didático)**

1. PostgreSQL no Docker (`docker compose up postgres`) ou local na 5432.
2. Backend: Maven / Spring na porta **8080**.
3. Frontend: `npm run dev` na **5173**; proxy `/api` → 8080.

**B) Docker Compose completo** (`docker-compose.yml`)

- `postgres` — volume `postgres_data`
- `backend` — porta 8080, volume `uploads_data` em `/data/uploads`
- `frontend` — Nginx na porta 80, `proxy_pass` para `http://backend:8080/api/`

**C) Produção (configuração, não um script único no repo)**

Comentários em `.env.example` e `frontend/vercel.json` indicam frontend na Vercel e API em serviço tipo Render, com `VITE_API_URL` apontando para a API e `CORS_ORIGINS` incluindo o domínio do site. Isso é **como o projeto espera ser hospedado**, não um arquivo de deploy automático completo.

### 9.2 Variáveis — o que é código vs configuração

O Java lê `application.yml`. Quase tudo importante vem de `${NOME:padrão}`.

| Variável | Efeito |
| --- | --- |
| `SPRING_DATASOURCE_*` | Onde está o Postgres |
| `JWT_SECRET` | Assinatura do token (obrigatória, ≥ 32) |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Primeiro admin se a tabela estiver vazia |
| `CORS_ORIGINS` | Quem o navegador pode chamar |
| `APP_UPLOAD_DIR` | Pasta local das fotos |
| `APP_STORAGE_PROVIDER` / `SUPABASE_*` | Fotos locais ou Supabase |
| `ORDER_RETENTION_DAYS` / `ORDER_CLEANUP_CRON` | Limpeza automática |
| `PORT` | Porta HTTP (Render costuma injetar) |
| `VITE_API_URL` | Só no **build** do frontend |

**Implementado:** o código lê essas variáveis.  
**Configuração:** os valores no servidor.  
**Não implementado:** painel visual para editar JWT ou CORS.

### 9.3 Imagens de produto

`ImageStorageService.store`:

- Se Supabase estiver habilitado → sobe `products/{uuid}.ext` e o banco guarda esse caminho.
- Se o banco for Supabase e as chaves faltarem → **erro** (não finge que salvou no disco).
- Caso contrário, em modo local → arquivo em `APP_UPLOAD_DIR`.
- O cliente baixa `GET /api/public/images/{filename}`.

### 9.4 Frontend em produção (Docker)

`frontend/Dockerfile`: `npm run build` → pasta `dist` → Nginx. `nginx.conf` faz `try_files ... /index.html` (rotas do React não são arquivos reais no disco). `/api/` é proxy no Compose. Na Vercel, o rewrite de `vercel.json` só cobre o SPA; a API fica em outro host (`VITE_API_URL`).

---

## 10. Testes e manutenção

### 10.1 Por que testar neste projeto

Você (e a IA) mudam o código rápido. O teste é a memória do que **não pode quebrar**: transição de status, desconto, XLSX, login.

Dois tipos:

| Tipo | Onde | O que prova |
| --- | --- | --- |
| Unidade / regra pura | `*Test.java`, `*.test.ts` | Uma função, sem servidor (ex.: `DiscountCalculator`, `publicDiscounts.ts`) |
| Integração (`*IT.java`) | Spring + Testcontainers Postgres | HTTP real, banco real (ex.: `OrderFlowIT`, `SalesDashboardIT`, `AdminSecurityIT`) |

### 10.2 Como executar

Na pasta do frontend:

```bash
cd frontend
npm test
```

Na pasta do backend (Maven instalado; precisa de Docker para os `*IT`):

```bash
cd backend
mvn test
```

O `pom.xml` inclui `*Test.java` e `*IT.java` no Surefire. O perfil `test` está em `backend/src/test/resources/application-test.yml` (agendamento desligado, rate limit de pedidos alto, upload em pasta temporária).

### 10.3 Como depurar um erro (método que você pode repetir)

1. **Reproduza** com o menor passo (um produto, loja aberta, um extra).
2. **Veja a aba Network** do navegador: URL, status, corpo da resposta `{ message }`.
3. **Anote o caminho** (`POST /api/public/orders`? `PATCH /api/admin/orders/3/status`?).
4. **Abra o controller** correspondente e o service.
5. **Confira o banco** se o pedido / produto existe (DBeaver, `psql`, ou um teste).
6. **Não adivinhe CORS** se o status for falha de rede: OPTIONS + `CORS_ORIGINS`.
7. **Não adivinhe JWT** se for 401: token no `sessionStorage`, validade, `tokenVersion`.

Tradução rápida de sintomas:

| Sintoma | Hipótese primeira | Arquivo |
| --- | --- | --- |
| “Estamos fechados” | `is_open = false` | `StoreSettingsService`, `OrderService` |
| “Pedido abaixo do mínimo” | subtotal < `min_order_amount` | `OrderService` ~ linha do `min` |
| “Adicional inválido” | extra não ligado ao produto | `CatalogAdminService.isExtraAllowed` |
| Excel em branco / inválido | bytes sem assinatura `PK` ou blob revogado cedo | `PoiOrderReportWriter`, `historyClear.ts` |
| Admin cai no login | 401, token sumiu | `JwtAuthFilter`, `adminAuth.ts` |
| Failed to fetch | API fora, CORS, `VITE_API_URL` | `api.ts`, `SecurityConfig` |
| Dois pedidos iguais | faltou `Idempotency-Key` | `checkoutAttempt.ts`, `OrderService` |

### 10.4 Como adicionar uma funcionalidade sem quebrar as atuais

Checklist deste repositório:

1. **A regra é do servidor?** Preço, status, aberto/fechado, desconto → backend primeiro.
2. **Precisa de coluna nova?** Crie `V13__....sql`. Não edite V1–V12 já aplicados. Ajuste a entidade JPA.
3. **DTO + validação** se a API ganhar campo.
4. **Service + teste** (`*Test` da conta, `*IT` do fluxo HTTP).
5. **Frontend:** tipo em `types.ts`, método em `api.ts`, tela, teste da regra pura se fizer conta.
6. Rode `mvn test` e `npm test`.
7. Não altere JWT, WhatsApp, estoque-disponibilidade ou abertura da loja “no meio” de outra feature — esses eixos já são sensíveis.

**Exemplo de evolução segura:** novo campo “observação da loja” no pedido. Migration → coluna em `orders` → getter/setter em `Order` → DTO admin → `AdminOrders` mostra. Teste IT cria pedido e lê o campo.

**Exemplo de evolução perigosa:** “aplicar dois descontos ao mesmo tempo”. Isso muda `DiscountCalculator` e todos os testes de preview/WhatsApp. Faça o teste **antes** de mudar a conta.

---

## 11. Sequência de estudos (prioridade)

Estude nesta ordem. Cada bloco desbloqueia o seguinte.

| Ordem | Tema | Por quê primeiro |
| --- | --- | --- |
| 1 | Cliente × API × banco | Sem isso o resto é lista de nomes |
| 2 | Rotas React + `api.ts` + `cart.ts` | Você vê o pedido nascer |
| 3 | `PublicController` + `OrderService.create*` | Fluxo que paga o aluguel do sistema |
| 4 | Tabelas `orders` / `products` + Flyway | Você para de ter medo do SQL |
| 5 | Status, loja aberta, disponibilidade | Operação do dia |
| 6 | Desconto + preview | Conta em dois lugares |
| 7 | JWT + `SecurityConfig` | Painel |
| 8 | Dashboard + XLSX + cleanup | Relatório e retenção |
| 9 | Docker / env / imagens | Colocar no ar |
| 10 | Testes IT | Autonomia para mudar |

---

## 12. Plano de estudos prático

Faça **uma etapa por sessão** (45–90 min). No fim de cada uma, você deve conseguir explicar em voz alta o que leu, **sem olhar o guia**.

### Etapa 1 — Mapa mental (fundamentos)

**Estudar:** o que é HTTP, JSON, porta, cliente e servidor.

**Ler:** esta seção 1; `docker-compose.yml` (só os três services).

**Comando:** nenhum obrigatório. Se quiser ver as portas: `docker compose ps` com o compose no ar.

**Exercício:** desenhe no papel as caixas Cliente, API e Banco. Escreva uma seta com `GET /api/public/catalog`. Se você colocou o React falando direto com o Postgres, recomece.

### Etapa 2 — Frontend: do clique ao `fetch`

**Ler, nesta ordem:**

1. `frontend/src/main.tsx`
2. `frontend/src/App.tsx`
3. `frontend/src/api.ts` (`api`, `publicApi`, `buildApiHeaders`)
4. `frontend/src/cart.ts`
5. `frontend/vite.config.ts` (proxy)

**Comando:**

```bash
cd frontend && npm test
```

**Exercício:** no `api.ts`, explique por que `createOrder` manda `Idempotency-Key` e `catalog()` não manda `Authorization`. Escreva a resposta em um bloco de notas.

### Etapa 3 — Cardápio e checkout

**Ler:** `HomePage.tsx` (o `useEffect` que carrega loja/catálogo), `catalogAvailability.ts`, `CheckoutPage.tsx` (`onSubmit`), `whatsapp.ts`, `useServerOrderTotals.ts`.

**Exercício:** com a loja fechada no painel, tente adicionar um item e enviar. Anote a mensagem. Depois abra `OrderService` e ache o `if (!settings.isOpen())`.

### Etapa 4 — Backend: uma requisição inteira

**Ler:** `PublicController.java` (todos os `@GetMapping` / `@PostMapping`), `OrderService.createFromPublicRequest` e `createOwned`, `GlobalExceptionHandler.java`.

**Comando:**

```bash
cd backend && mvn -Dtest=WhatsAppMessageBuilderTest test
```

**Exercício:** escolha um erro (`Pedido abaixo do mínimo`, `Adicional inválido`, `Transição de status inválida`). Digite o texto no projeto (busca) e siga até o `throw new ApiException`. Escreva: usuário fez X → método Y → status Z.

### Etapa 5 — Banco e Flyway

**Ler:** `V1__init.sql` (só as `CREATE TABLE`), `V2`, `V5`, `V11`, `V12`. Depois a entidade `Order.java` e `Product.java`.

**Exercício:** abra `Product.java` e confirme que **não** existem `stockQty` / `trackStock`. Abra o V5 e leia o comentário. Explique a um colega: “estoque aqui é disponível ou esgotado”.

**Desafio extra:** no Postgres, `SELECT public_code, order_date, status, total FROM orders ORDER BY id DESC LIMIT 5;` depois de fazer um pedido de teste.

### Etapa 6 — Regras do dia a dia

**Ler:** `ALLOWED_TRANSITIONS` em `OrderService`, `AdminOrders.tsx` (constante espelhada), `StoreSettings.setOpen`, `DiscountCalculator` (comentário da classe + `choose`).

**Comando:**

```bash
cd backend && mvn -Dtest=DiscountIT test
```

**Exercício:** invente uma promoção de 10% na categoria Burgers com mínimo 50. No papel, calcule um carrinho de R$ 40 e um de R$ 60. Confira no `DiscountCalculator.meetsMinPurchase` se você acertou o critério (valor elegível).

### Etapa 7 — Segurança do admin

**Ler:** `AuthService.java`, `JwtService.generate`, `JwtAuthFilter`, `SecurityConfig.filterChain` (o bloco `authorizeHttpRequests`), `AdminLayout.tsx`, `setToken` em `api.ts`.

**Comando:**

```bash
cd backend && mvn -Dtest=AdminSecurityIT test
```

**Exercício:** sem token, chame no terminal (API no ar):

```bash
curl -i http://localhost:8080/api/admin/orders
```

Você deve ver **401**. Depois explique por que `/api/public/catalog` devolve 200 sem token.

### Etapa 8 — Relatório e manutenção

**Ler:** `AdminSalesController.export`, `SalesHistoryService.export`, `PoiOrderReportWriter.write`, `frontend/src/historyClear.ts` (`xlsxBlobFromResponse`), `OrderCleanupService`.

**Comando:**

```bash
cd backend && mvn -Dtest=PoiOrderReportWriterTest,SalesDashboardIT test
```

**Exercício:** abra um `.xlsx` gerado e confira as duas abas. Se o período for vazio, a célula deve dizer que não há registros — não um arquivo furado.

### Etapa 9 — Você já “manda” no projeto?

Feche este arquivo e tente responder sem colar:

1. Onde o total oficial é calculado na confirmação?
2. Por que mudar o preço do Classic Burger não altera um pedido de ontem?
3. O que acontece se o cliente clicar duas vezes em confirmar?
4. Quem abre o WhatsApp: o servidor ou o navegador?
5. O que você cria primeiro para um campo novo no pedido: tela, entidade ou migration?

Se travar em alguma, volte só à etapa daquela pergunta. Autonomia é isso: saber **onde olhar**, não decorar o Spring inteiro.

---

## 13. Conferência final (este guia × o repositório)

Antes de encerrar a redação, estes pontos foram checados no código:

- Rotas públicas e admin batem com `App.tsx` e os três controllers admin/auth/public.
- Stack frontend = React 18 + TS + Vite + Tailwind + Router + Vitest; sem Redux/axios.
- Stack backend = Spring Boot 3.3.5, Java 21, Security, JPA, Flyway, jjwt, POI, Testcontainers — como no `pom.xml`.
- WhatsApp = montagem de URL, não API oficial.
- Estoque por quantidade = removido no V5; disponibilidade permanece.
- Pagamento = enum + `payment_paid`; sem gateway.
- Imagens = local e/ou Supabase, conforme configuração.
- Deploy local = `docker-compose.yml`; SPA Vercel = `vercel.json`; Nginx proxy = `frontend/nginx.conf`.
- Testes = `npm test` e `mvn test`, incluindo `*IT`.

Se no futuro o código mudar (nova migration, nova rota), atualize **este guia na mesma hora**. Um caderno desatualizado ensina o sistema errado.
