---
type: quest
id: Q24
status: todo
runtimes: [jvm, postgresql, valkey]
---
# Q24 복합 장애 대응과 복구 game day

> [[00-START-HERE|시작 안내]] · [[Q16-jvm-memory-diagnostics|Q16 JVM 메모리 진단]] · [[Q17-jvm-concurrency-diagnostics|Q17 JVM 동시성 진단]] · [[Q21-postgresql-pitr|Q21 PostgreSQL PITR]] · [[Q22-postgresql-streaming-replication-failover|Q22 PostgreSQL failover]] · [[Q23-valkey-sentinel-failover|Q23 Valkey Sentinel failover]]

배포·migration·timeout/retry·관측·권한을 함께 훈련하는 선택 경로는 [[Q30-practical-team-drill|Q30 통합 운영 훈련]]에서 이어집니다.

## 왜

실제 장애는 JVM 프로세스, 연결 풀, 데이터베이스 복제·복구, 관측·의사소통이 겹칩니다. 복구 명령을 아는 것만으로는 서비스 복구가 증명되지 않습니다. 누가 결정을 내리고, 어떤 사용자 요청을 정상으로 볼지, 복구 데이터의 정확성을 누가 확인할지 사전에 합의하고 반복 훈련해야 합니다.

이 카드는 PITR·failover·JVM 진단 실험을 안전한 incident-response curriculum으로 연결합니다. 여기서는 운영 시스템을 중지하거나 장애를 주입하지 않습니다. production 훈련은 서비스 소유자·DBA·on-call·보안/변경 담당의 승인, 범위가 제한된 대상, 감시자, 자동·수동 abort 기준과 복구 책임자가 준비된 뒤에만 별도 절차로 진행합니다.

## 읽을 곳

- [NIST SP 800-34 Rev. 1: Contingency Planning Guide](https://nvlpubs.nist.gov/nistpubs/legacy/sp/nistspecialpublication800-34r1.pdf): BIA, contingency plan, test/training/exercises, RTO/RPO
- [PostgreSQL 19 §25.3 PITR](https://www.postgresql.org/docs/19/continuous-archiving.html) · [§26.3 Failover](https://www.postgresql.org/docs/19/warm-standby-failover.html)
- [Valkey Sentinel](https://valkey.io/topics/sentinel/) · [Valkey replication과 `WAIT`](https://valkey.io/topics/replication/)
- [Q16 JVM memory/JFR](https://github.com/coralstay/runtime-journey/blob/main/notes/quests/Q16-jvm-memory-diagnostics.md) · [Q17 JMM/thread dump](https://github.com/coralstay/runtime-journey/blob/main/notes/quests/Q17-jvm-concurrency-diagnostics.md)

## 공통 언어와 합격 기준

실험 전에 시스템을 소유한 업무 담당자와 함께 정의합니다. 숫자는 비즈니스 영향 분석(BIA)과 서비스 계약에서 정하며, 카드가 대신 정하지 않습니다.

| 용어 | 훈련 전에 합의할 정의 | 개인 기록에 남길 근거 |
|---|---|---|
| SLI (service level indicator) | 사용자가 정상 서비스라고 볼 수 있는 측정 가능한 신호와 성공 판정 | 대표 사용자 요청, 성공률·오류율·latency 및 측정 창 |
| MTD (maximum tolerable downtime) | 업무 기능이 중단된 채 허용 가능한 최대 기간 | 업무 소유자의 영향 분석·승인 |
| RTO (recovery time objective) | 시스템/업무 기능을 허용 가능한 상태로 회복해야 하는 목표 기간. 보통 MTD보다 짧게 잡음 | 시작 사건, 끝 조건, 승인한 시간 예산 |
| RPO (recovery point objective) | 장애 후 복구되어야 할 데이터의 허용 가능한 시점, 즉 업무가 허용하는 최대 데이터 손실 범위 | 마지막으로 승인된 commit/event와 복구 데이터에서 확인한 마지막 유효 event |
| 실제 관찰 | 한 회의 훈련에서 측정한 결과. 목표값과 같다는 보장은 없음 | UTC timeline, 검사 결과, 누락/중복/재처리한 event |

RTO 시계는 서버 프로세스가 다시 뜬 시각에서 끝내지 않습니다. 승인한 사용자 SLI와 데이터 정확성 검사까지 통과한 시점을 종료로 정합니다. RPO는 단순히 최신 파일의 timestamp를 읽는 것이 아니라, 마지막으로 client에 성공을 확인한 업무 event와 복구 후 검증된 event sequence를 비교합니다.

## 예측 먼저

개인 비공개 보관함에 `Q24 가설`을 만들고, 각 훈련 구간 직전에 그 질문만 예측합니다.

| 운영·복구 | 내 예측과 근거 |
|---|---|
| 1. JVM thread dump/JFR, DB replication 상태, user-facing SLI 중 어떤 관찰이 각 계층의 상태를 보여 주며, 무엇은 단독으로 설명하지 못할까? | |
| 2. 복합 장애에서 어떤 시점을 RTO 시작·종료로 정해야 사용자 영향과 맞을까? | |
| 3. “마지막으로 성공했다고 응답한 요청”과 복구 뒤 데이터가 다르면 RPO와 중복 처리 위험을 어떻게 조사할까? | |
| 4. 다중 장애에서 무엇을 먼저 복구하고, 어떤 안전 조건 전에는 traffic을 다시 보내지 않을까? | |
| 5. 한 번의 성공한 game day로 어떤 보장을 할 수 없을까? | |

## 단계 0 — 시스템·사람·중단 기준을 먼저 정의

실습 데이터를 만들기 전에 시스템 소유자와 아래 항목을 작성합니다. 학습용 가상 서비스라면 실제 민감 데이터를 사용하지 말고 synthetic event만 사용합니다.

1. 대상 서비스, JVM process, PostgreSQL/Valkey dependency, client endpoint와 dependency map을 그립니다.
2. 핵심 사용자 작업 하나와 정상 판정 SLI를 구체화합니다. “서버가 살아 있음”을 사용자 기능 성공과 동일시하지 않습니다.
3. 업무 owner와 on-call이 MTD·RTO·RPO 목표를 승인합니다. 복구 후 reconciliation과 재처리 시간을 MTD에 포함할지 확인합니다.
4. baseline의 JVM heap/GC/thread 상태, DB replica lag·archive age·readiness, Valkey role·Sentinel quorum·persistence 상태를 어디서 볼지 적습니다.
5. 담당자를 Incident Commander(IC), application lead, database lead, observer/timekeeper로 배정합니다. 한 사람만 참여한다면 기록과 명령 실행을 시간순으로 분리합니다.
6. 격리 경계, synthetic data 확인, 통신 채널, escalation 연락처, 중단 조건, rollback/restore 담당자를 기록합니다.

모르는 값은 추측하지 않고 `확인 필요`로 남긴 뒤 실험 전에 owner와 확인합니다. 운영 데이터·계정·secret을 개인 기록이나 공개 저장소에 붙여넣지 않습니다.

## 단계 1 — table-top: 명령 실행 없이 판단 연습

Q16·Q17·Q21·Q22·Q23을 읽고 한 시나리오를 선택합니다. 예를 들어 **JVM 요청 지연/작업자 고갈과 PostgreSQL primary 장애가 겹친 상황**입니다. 이 구간에서는 서비스를 건드리지 않습니다.

- 진행자는 시간순으로 제한된 증상 카드만 제시합니다: user-facing latency/error 증가 → JVM 관찰 증거 → DB primary unavailable 및 복제 상태 → 승격 뒤 client 재연결·데이터 검사 이슈.
- 각 역할은 가설, 관찰할 지표·log, 담당자, 다음 안전 행동을 먼저 말하고 시각과 근거를 기록합니다. 진단 결과나 정답은 미리 배포하지 않습니다.
- `kill`, failover, 복원은 실제 대상에서 실행하지 않습니다. 한 단계마다 “현재 증거로 확정된 사실”과 “아직 가설인 것”을 구분합니다.
- 종료 뒤 timeline을 대조해 누락된 alert, 권한, runbook, 데이터 검증, 의사소통 절차를 action item으로 남깁니다.

진행자가 없다면 한 번에 한 증상만 읽고, 직접 관찰할 지표와 선택할 행동을 먼저 기록한 다음 다음 증상을 공개하는 방식으로 self-tabletop을 진행합니다.

## 단계 2 — 격리 실험으로 각 복구 절차 재현

실제 장애를 한 번에 섞기 전에 component runbook을 독립적으로 검증합니다. 새 disposable container/network를 만들고 각 카드의 ID 검사·network 조건·정리 순서를 그대로 따릅니다.

1. **JVM**: Q16에서 heap/JFR 관찰, Q17에서 thread 상태와 thread dump를 수집합니다. 관찰이 service latency의 원인임을 입증하는지 별도 질문으로 남깁니다.
2. **PITR**: Q21에서 base backup + archived WAL로 복구합니다. restore target과 데이터 검증, 실제 수행시간을 측정합니다.
3. **PostgreSQL failover**: Q22에서 새 primary로 promote한 뒤 fencing·client endpoint·재구성 누락을 확인합니다.
4. **Valkey failover**: Q23에서 Sentinel quorum·승격·key 상태·재조회 절차를 측정합니다.
5. 각 실험 후 자원을 정리하고, 다음 실험 전 이전 ID·network가 남지 않았는지 Docker 상태에서 확인합니다. 모르는 container를 이름 패턴으로 삭제하지 않습니다.

각 절차의 실행 실패, 환경 오류, readiness 지연, 정상 결과를 다른 상태로 기록합니다. 실험 결과가 실제 업무 시스템의 RTO/RPO 달성 증거라고 표시하지 않습니다.

## 단계 3 — 승인된 non-production 복합 drill

이 단계에는 실제 service의 격리된 staging/훈련 복사본과 관측 도구가 필요합니다. 카드만으로 application stack을 자동 생성하지 않습니다. 해당 환경이 없거나 담당 승인이 없으면 단계 0–2까지만 완료하고 이 단계를 생략합니다.

**Preflight**

- 대상·계정·시간창·synthetic data·허용된 fault·포함/제외할 dependency를 문서화합니다.
- 가장 최근의 검증된 backup/restore 경로와 rollback 방법을 사전에 확인합니다. observability, on-call, 접근 권한, 통신, 중단 담당이 준비되지 않으면 시작하지 않습니다.
- 한 번에 fault 한 종류만 넣고, 안정된 baseline이 확인된 다음 다음 inject를 승인합니다. primary-loss를 시험할 때는 해당 카드의 전용 격리 자원을 사용합니다.
- observer가 사용자 SLI, JVM, DB/Valkey, deployment/incident timeline을 같은 UTC 기준으로 수집할 수 있는지 확인합니다.

**Exercise injects**

진행자는 아래 inject를 순서대로 하나씩 제공합니다. 각 inject에서 먼저 예측과 관찰 계획을 적고, IC가 실행 허용 또는 중단을 선언합니다.

| Inject | 진행자가 전달할 사실 | 먼저 답할 질문 |
|---|---|---|
| A | 사용자 요청의 latency/error가 기준선을 벗어남 | SLI 확인, 영향 범위, 먼저 수집할 JVM·dependency 증거는? |
| B | JVM process가 살아 있지만 요청 처리 지연이 계속됨 | thread dump/JFR/heap·GC 중 어떤 관찰이 가설을 구분할까? |
| C | 데이터 primary가 응답하지 않고 replica·Sentinel 상태에 차이가 보임 | 복제 진행·quorum·fencing을 어떤 증거로 확인하고 승격 권한은 누구에게 있는가? |
| D | 승격 후 새 연결은 되지만 사용자 요청의 일부가 timeout/retry 상태 | 요청 결과가 모호한 경우 duplicate/idempotency와 event reconciliation을 어떻게 확인할까? |
| E | 서비스 process와 데이터 계층은 응답하지만 합의한 SLI가 불안정함 | 복구 완료 선언 전에 어떤 연속 안정성·데이터 정확성 검사가 필요한가? |

각 실제 fault는 승인된 staging에서 그 환경의 공식 runbook과 fault injection 수단으로만 수행합니다. 이 표는 `docker kill`을 production에 실행하라는 지시가 아닙니다. 실험 중 안전 조건이 깨지거나 범위 밖의 데이터·고객 영향이 보이면 IC가 즉시 중단하고 rollback/restore 담당자가 승인된 복구 절차를 시작합니다.

## 타임라인·증거 기록 틀

아래는 개인 비공개 보관함에 직접 작성할 양식입니다. 이번 결과·가설·예측을 저장소에 적지 않습니다.

| UTC 시각 | 역할 | 관찰/증거 출처 | 확정 사실 또는 가설 | 승인한 action | SLI·data 검증 결과 |
|---|---|---|---|---|---|
| | | | | | |

훈련 전에는 목표 MTD/RTO/RPO, 시작 이벤트와 종료 판정, synthetic workload를 확정합니다. 훈련 후에는 실제 RTO, 복구 지점, 복구된·누락·중복된 acknowledged event, retry/reprocess 비용, 결정 지연과 alert 누락을 기록합니다. 표본이 작거나 clock synchronization이 불완전하면 측정 한계를 명시합니다.

## 단계 4 — production game day로 나아가는 조건

실제 production exercise는 이 문서의 기본 실습이 아닙니다. 다음 조건을 **모두** 충족하고 서비스·보안·변경관리 담당이 서면 승인한 경우에만 조직의 game-day 정책을 따릅니다.

- business owner가 위험·목표·대상 사용자 범위를 승인하고, on-call/incident commander와 영향 대응 인력이 참석함
- 격리·blast radius 제한, 명시적 stop/abort trigger, 자동 감시, 담당자 권한, 즉시 rollback 또는 restore 경로가 검증됨
- 백업 복구가 최근 동일 계열 환경에서 성공했고 data reconciliation 담당·절차가 있음
- 고객 영향, 데이터 손실, 비용·용량 상한과 공지·상향 보고 계획을 이해관계자가 승인함
- 훈련 결과를 incident report/action item으로 검토하고, 수정 뒤 재시험 날짜·책임자를 배정함

조건 중 하나라도 없으면 production fault injection을 하지 않습니다. 대신 table-top, isolated lab, staging 순으로 남아 있는 runbook과 관측 공백을 보완합니다. 이 카드는 특정 회사의 승인 절차·실제 HA 제품·규제 의무를 대체하지 않습니다.

## 사후 검토와 완료 조건

blameless review에서 “누가 실수했나” 대신 “어떤 시스템 조건·정보·권한이 판단을 어렵게 했나”를 찾습니다. 발견을 담당자·기한·검증 방법이 있는 개선 항목으로 전환합니다.

- [ ] SLI, MTD, 목표 RTO/RPO의 소유자와 근거를 기록함
- [ ] JVM 증거와 데이터 계층 증거를 구분하고 timeline으로 연결함
- [ ] target과 실제 복구시간·data point를 서로 구분함
- [ ] 복합 drill의 범위, abort trigger, 권한, 재처리·정합성 검증이 명시됨
- [ ] production 실행을 했다면 승인·범위·결과를 기록하고, 하지 않았다면 하지 않은 이유를 남김
- [ ] 각 개선 항목의 담당자·기한·재시험 조건을 정함