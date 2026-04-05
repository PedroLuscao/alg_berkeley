# Algoritmo de Berkeley — Sincronização de Relógios Distribuídos

Implementação acadêmica do **Algoritmo de Berkeley** para sincronização de relógios em sistemas distribuídos, utilizando **Spring Boot 4** com comunicação via **sockets TCP**.

---

## Sobre o Algoritmo

O algoritmo de Berkeley é um método para sincronizar relógios em sistemas distribuídos. Em vez de usar uma fonte de tempo externa (como NTP), ele calcula a **média dos relógios de todos os nós** e ajusta cada um para essa média.

### Passos

| Passo | Quem | Ação |
|-------|------|------|
| 1 | Coordenador → Clientes | Envia `TIME_REQUEST:{tempo}` via TCP |
| 2 | Clientes → Coordenador | Responde `TIME_RESPONSE:{diferenca}` (tempoCliente - tempoCoordenador) |
| 3 | Coordenador | Calcula a média de todas as diferenças (incluindo a sua = 0) |
| 4 | Coordenador → Clientes | Envia `TIME_ADJUST:{ajuste}` onde ajuste = média − diferença |
| 5 | Clientes + Coordenador | Aplicam o ajuste ao relógio local |

### Protocolo TCP (linha a linha)

```
Coordenador → Cliente:  TIME_REQUEST:1712345678900
Cliente → Coordenador:  TIME_RESPONSE:5000          (adiantado 5s)
Coordenador → Cliente:  TIME_ADJUST:-3000           (atrasar 3s)
Cliente → Coordenador:  ACK
```

---

## Stack Tecnológica

- **Java 17**
- **Spring Boot 4.0.3**
- **Spring Data JPA** (H2 in-memory para log de sincronizações)
- **Lombok**
- **Comunicação:** Sockets TCP raw (java.net.Socket / ServerSocket)

---

## Estrutura do Projeto

```
src/main/java/br/com/api/mice/berkeley/
├── AlgBerkeleyApplication.java          # Entry point
├── config/
│   ├── BerkeleyProperties.java          # Configurações do algoritmo e peers
│   └── NodeProperties.java              # Configurações deste nó
├── controller/
│   └── BerkeleyController.java          # REST API (trigger e status)
├── dto/
│   ├── NodeStatusDTO.java               # Status do relógio do nó
│   ├── NodeSyncInfoDTO.java             # Info de sincronização por nó
│   └── SyncResultDTO.java               # Resultado completo de uma rodada
├── entity/
│   └── SyncLogEntity.java               # Entidade JPA (log histórico)
├── repository/
│   └── SyncLogRepository.java           # Repositório JPA
├── service/
│   ├── ClockService.java                # Gerencia o relógio lógico com offset
│   └── BerkeleyServerService.java       # Implementação do algoritmo (coordenador)
└── tcp/
    └── BerkeleyTcpServer.java           # Servidor TCP (lado cliente do algoritmo)
```

---

## Configuração

Cada instância da aplicação representa **um nó** do sistema distribuído. Configure via `application.properties` ou variáveis de ambiente.

### Variáveis de Ambiente / Propriedades

| Propriedade | Env | Padrão | Descrição |
|-------------|-----|--------|-----------|
| `server.port` | `NODE_PORT` | `8081` | Porta HTTP |
| `node.id` | `NODE_ID` | `1` | ID único do nó |
| `node.host` | `NODE_HOST` | `localhost` | Host deste nó |
| `node.tcp-porta` | `NODE_TCP_PORT` | `9091` | Porta TCP do servidor Berkeley |
| `berkeley.is-coordinator` | `IS_COORDINATOR` | `true` | Se este nó é o coordenador |
| `berkeley.simulated-offset-ms` | `SIMULATED_OFFSET` | `0` | Offset inicial simulado (ms) |

### Peers (apenas para o coordenador)

Configure em `application.properties`:

```properties
berkeley.peers[0].id=2
berkeley.peers[0].host=localhost
berkeley.peers[0].tcp-porta=9092

berkeley.peers[1].id=3
berkeley.peers[1].host=localhost
berkeley.peers[1].tcp-porta=9093
```

---

## Como Executar (3 instâncias simulando nós diferentes)

### Pré-requisitos

- Java 17+
- Maven 3.9+

### Build

```bash
mvn clean package -DskipTests
```

### Instância 1 — Coordenador (Nó 1)

```bash
java -jar target/alg-berkeley-0.0.1-SNAPSHOT.jar \
  --NODE_ID=1 \
  --NODE_PORT=8081 \
  --NODE_TCP_PORT=9091 \
  --IS_COORDINATOR=true \
  --SIMULATED_OFFSET=0
```

### Instância 2 — Cliente (Nó 2, relógio adiantado 5 segundos)

```bash
java -jar target/alg-berkeley-0.0.1-SNAPSHOT.jar \
  --NODE_ID=2 \
  --NODE_PORT=8082 \
  --NODE_TCP_PORT=9092 \
  --IS_COORDINATOR=false \
  --SIMULATED_OFFSET=5000
```

### Instância 3 — Cliente (Nó 3, relógio atrasado 3 segundos)

```bash
java -jar target/alg-berkeley-0.0.1-SNAPSHOT.jar \
  --NODE_ID=3 \
  --NODE_PORT=8083 \
  --NODE_TCP_PORT=9093 \
  --IS_COORDINATOR=false \
  --SIMULATED_OFFSET=-3000
```

---

## API REST

| Método | Endpoint | Nó | Descrição |
|--------|----------|----|-----------|
| `GET` | `/api/berkeley/status` | Qualquer | Status do relógio e configuração do nó |
| `POST` | `/api/berkeley/sync` | Coordenador | Dispara uma rodada de sincronização |
| `POST` | `/api/berkeley/clock/offset` | Qualquer | Define offset manual (para testes) |
| `GET` | `/api/berkeley/historico` | Coordenador | Histórico das últimas sincronizações |
| `GET` | `/h2-console` | Qualquer | Console H2 (para inspecionar o banco) |

---

## Testando

Veja o guia completo de testes na seção **Como Testar** abaixo.

### 1. Verificar status antes da sincronização

```bash
# Nó 1 (coordenador) - offset 0
curl http://localhost:8081/api/berkeley/status

# Nó 2 (cliente) - adiantado 5s
curl http://localhost:8082/api/berkeley/status

# Nó 3 (cliente) - atrasado 3s
curl http://localhost:8083/api/berkeley/status
```

### 2. Disparar sincronização

```bash
curl -X POST http://localhost:8081/api/berkeley/sync
```

**Resultado esperado:**
- Nó 1 (offset 0): média aplicada ≈ +667ms
- Nó 2 (offset +5000ms): ajuste = média − 5000 ≈ −4333ms
- Nó 3 (offset −3000ms): ajuste = média − (−3000) ≈ +3667ms
- Todos os nós ficam com offset próximo à média: (0 + 5000 + (−3000)) / 3 ≈ 667ms

### 3. Verificar status depois

```bash
curl http://localhost:8081/api/berkeley/status
curl http://localhost:8082/api/berkeley/status
curl http://localhost:8083/api/berkeley/status
```

Os três relógios devem estar aproximadamente iguais.
