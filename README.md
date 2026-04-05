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
- **PostgreSQL** (schema `berkeley` dentro do banco `api_mice_replicacao`)
- **Spring Data JPA** (log histórico de sincronizações)
- **Lombok**
- **Comunicação:** Sockets TCP raw (`java.net.Socket` / `ServerSocket`)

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

Cada instância da aplicação representa **um nó** do sistema distribuído.

### Variáveis de Ambiente

| Env | Padrão | Descrição |
|-----|--------|-----------|
| `NODE_ID` | `1` | ID único do nó |
| `NODE_PORT` | `8081` | Porta HTTP |
| `NODE_TCP_PORT` | `9091` | Porta TCP do servidor Berkeley |
| `IS_COORDINATOR` | `true` | Se este nó é o coordenador |
| `SIMULATED_OFFSET` | `0` | Offset inicial simulado em ms (simula drift) |

### Peers (configurados no `application.properties` do coordenador)

```properties
berkeley.peers[0].id=2
berkeley.peers[0].host=localhost
berkeley.peers[0].tcp-porta=9092

berkeley.peers[1].id=3
berkeley.peers[1].host=localhost
berkeley.peers[1].tcp-porta=9093
```

---

## API REST

| Método | Endpoint | Nó | Descrição |
|--------|----------|----|-----------|
| `GET` | `/api/berkeley/status` | Qualquer | Status do relógio e offset atual |
| `POST` | `/api/berkeley/sync` | Coordenador | Dispara uma rodada de sincronização |
| `POST` | `/api/berkeley/clock/offset` | Qualquer | Define offset manual (para testes) |
| `GET` | `/api/berkeley/historico` | Coordenador | Últimas 10 sincronizações gravadas |

---

## Como Executar e Testar

### 1. Build

```powershell
cd alg_berkeley
.\mvnw.cmd clean package -DskipTests
```

---

### 2. Iniciar os 3 nós (3 terminais separados)

**Terminal 1 — Nó 1 (Coordenador, relógio normal)**
```powershell
java -jar "target/alg-berkeley-0.0.1-SNAPSHOT.jar" --NODE_ID=1 --NODE_PORT=8081 --NODE_TCP_PORT=9091 --IS_COORDINATOR=true --SIMULATED_OFFSET=0
```

**Terminal 2 — Nó 2 (Cliente, relógio adiantado 5 segundos)**
```powershell
java -jar "target/alg-berkeley-0.0.1-SNAPSHOT.jar" --NODE_ID=2 --NODE_PORT=8082 --NODE_TCP_PORT=9092 --IS_COORDINATOR=false --SIMULATED_OFFSET=5000
```

**Terminal 3 — Nó 3 (Cliente, relógio atrasado 3 segundos)**
```powershell
java -jar "target/alg-berkeley-0.0.1-SNAPSHOT.jar" --NODE_ID=3 --NODE_PORT=8083 --NODE_TCP_PORT=9093 --IS_COORDINATOR=false --SIMULATED_OFFSET=-3000
```

---

### 3. Verificar os relógios ANTES da sincronização

```powershell
Invoke-RestMethod http://localhost:8081/api/berkeley/status  # offsetAtualMs: 0
Invoke-RestMethod http://localhost:8082/api/berkeley/status  # offsetAtualMs: 5000
Invoke-RestMethod http://localhost:8083/api/berkeley/status  # offsetAtualMs: -3000
```

---

### 4. Disparar a sincronização

```powershell
Invoke-RestMethod -Method POST -Uri "http://localhost:8081/api/berkeley/sync"
```

**Resultado esperado na resposta:**
```json
{
  "mediaMs": 667,
  "nosResponderam": 2,
  "nosFalharam": 0,
  "sucesso": true,
  "nos": [
    { "nodeId": 2, "diferencaMs": 5000, "ajusteMs": -4333, "sucesso": true },
    { "nodeId": 3, "diferencaMs": -3000, "ajusteMs": 3667, "sucesso": true }
  ]
}
```

> **Cálculo:** (0 + 5000 + (−3000)) / 3 = **667ms** de média  
> Nó 2: ajuste = 667 − 5000 = **−4333ms** (atrasa para chegar na média)  
> Nó 3: ajuste = 667 − (−3000) = **+3667ms** (adianta para chegar na média)  
> Coordenador: aplica **+667ms** no próprio relógio

---

### 5. Verificar os relógios DEPOIS da sincronização

```powershell
Invoke-RestMethod http://localhost:8081/api/berkeley/status  # offsetAtualMs: ~667
Invoke-RestMethod http://localhost:8082/api/berkeley/status  # offsetAtualMs: ~667
Invoke-RestMethod http://localhost:8083/api/berkeley/status  # offsetAtualMs: ~667
```

Os três `offsetAtualMs` devem ser iguais — prova de que o algoritmo funcionou.

---

### 6. Verificar o histórico no banco

```powershell
Invoke-RestMethod http://localhost:8081/api/berkeley/historico
```

Ou no DBeaver: banco `api_mice_replicacao` → schema `berkeley` → tabela `sync_log`.

---

### 7. Simular novo drift e sincronizar novamente

```powershell
# Atrasa o relógio do Nó 2 em 10 segundos
Invoke-RestMethod -Method POST -Uri "http://localhost:8082/api/berkeley/clock/offset" `
  -ContentType "application/json" `
  -Body '{"offsetMs": -10000}'

# Sincroniza novamente
Invoke-RestMethod -Method POST -Uri "http://localhost:8081/api/berkeley/sync"
```
