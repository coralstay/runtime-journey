---
type: quest
id: Q30
status: todo
runtimes: [jvm, postgresql, valkey]
---
# Q30 변경·운영·장애 대응 통합 훈련

> [[00-START-HERE|시작 안내]] · [[Q24-incident-recovery-game-day|Q24 복합 장애 훈련]] · [[Q25-deployment-and-rollback|Q25 배포와 롤백]] · [[Q26-database-migration|Q26 데이터베이스 마이그레이션]] · [[Q27-timeout-retry-idempotency|Q27 요청 신뢰성]] · [[Q28-observability-and-load|Q28 관측성과 부하]] · [[Q29-postgresql-least-privilege|Q29 최소 권한]]

## 왜

실무 상황은 한 기술의 명령을 외우는 것보다 변경 위험·사용자 영향·증거 수집·권한·복구·의사소통을 함께 다룹니다. 이 카드에서는 Q25–Q29의 격리 실험에서 배운 개념을 하나의 **안전한 non-production scenario**로 묶습니다. 실제 서비스 장애 주입이나 production 접근은 기본 과제가 아닙니다.

이 카드만으로 incident commander, on-call, production release 권한 또는 팀 숙련도가 증명되지는 않습니다. 실제 팀 훈련은 서비스 owner·보안·변경관리 승인과 해당 조직의 runbook이 있어야 합니다. 승인되지 않은 환경에서는 tabletop만 진행합니다.

## 읽을 곳

- [NIST SP 800-61 Rev. 3: Incident Response Recommendations and Considerations](https://csrc.nist.gov/pubs/sp/800/61/r3/final): 2025년 최종판, CSF 2.0에 맞춘 incident response 권고
- [Google SRE Book: Effective Troubleshooting](https://sre.google/sre-book/effective-troubleshooting/): 관측으로 가설을 구분하는 진단
- [Google SRE Book: Postmortem Culture](https://sre.google/sre-book/postmortem-culture/): blameless review와 후속 개선
- [Google SRE Workbook: Alerting on SLOs](https://sre.google/workbook/alerting-on-slos/): 사용자 목표 중심의 알림
- [[Q24-incident-recovery-game-day|Q24]]: SLI·RTO/RPO와 production 훈련 사전 조건

## 훈련 전 준비

실제 팀이 참여한다면 facilitator가 개인 기록이 아닌 훈련 전용 문서에 다음을 준비합니다. 민감한 계정·secret·고객 데이터는 훈련 자료에 포함하지 않습니다.

1. **대상과 권한**: tabletop인지 격리 lab인지 승인된 staging인지, 대상 주소·계정·시간창·허용 동작과 금지 동작을 명시합니다.
2. **역할**: Incident Commander, application lead, data lead, security/communications contact, observer/timekeeper를 배정합니다. 한 명이 여러 역할을 맡을 때 발언·행동·기록을 구분합니다.
3. **정상 판정**: 핵심 사용자 SLI, 시작 시각, RTO 종료 조건, 허용 데이터 손실 범위, synthetic operation 식별 방법을 owner와 정합니다.
4. **안전 중단**: 고객·production 자원 접근, 예상치 못한 데이터, 비용/부하 상한, rollback 불능, 권한 불명확, 관측 중단 중 하나라도 발생하면 중단하는 책임자를 지정합니다.
5. **복구 기준**: 검증된 backup/restore, 배포 rollback, DB 호환성, 재시도 중복 확인, credential 회수 등 무엇이 복구 완료를 구성하는지 정합니다.
6. **사전 점검**: 관련 Q25–Q29의 해당 local 실험을 완료하고, 잘못된 실행 순서와 환경 실패를 훈련 원인으로 오인하지 않도록 한다.

필수 조건이나 승인이 없으면 tabletop에서 멈춥니다. 이 카드에는 production에 장애를 넣는 명령이 없습니다.

## 예측 먼저

개인 보관함에 `Q30 가설`을 만들고, facilitator는 inject를 한 번에 하나만 공개합니다. 참가자는 토론 전에 개인적으로 관찰 증거·다음 행동·중단 조건을 먼저 기록합니다.

| 운영 상황 | 내 예측과 근거 |
|---|---|
| 1. 새 릴리스 직후 사용자 오류가 증가하지만 `/health`는 정상임 | |
| 2. 앱 rollback 뒤에도 일부 요청에서 데이터 형식 오류가 지속됨 | |
| 3. client timeout이 증가하고 재시도율과 DB 쓰기량이 함께 증가함 | |
| 4. latency p95가 나빠졌지만 평균 latency와 프로세스 상태는 안정적으로 보임 | |
| 5. 운영자가 긴급 조치에 필요한 권한을 갖지 않거나 secret 회수가 필요함 | |
| 6. 복구 후 서비스는 응답하지만 acknowledged operation과 저장 데이터가 일치하는지 불명확함 | |

## Tabletop — 판단·증거·의사소통

진행자는 아래 inject를 순차적으로 공개합니다. 이 구간은 명령을 실행하지 않습니다.

| Inject | 진행자에게서 받는 정보 | 팀이 기록할 근거 |
|---|---|---|
| A. 변경 | 배포와 DB schema 변경이 같은 시간대에 완료됨 | artifact/schema 버전, 승인된 rollout·rollback 조건, 호환성 증거 |
| B. 영향 | 한 사용자 작업에서 오류와 latency가 증가하나 process health는 정상 | SLI 범위·시각, 영향 사용자/요청, 첫 확인할 log·metric·trace |
| C. 불확정 결과 | 일부 client 요청은 timeout, server는 작업을 반영했을 수도 있음 | idempotency key·요청 ID, 확인 방법, 재시도와 중복 방지 기준 |
| D. 권한 | 복구 담당자가 필요한 DB 권한을 갖고 있지 않음 | 최소 권한 원칙, 승인된 escalation, secret/credential 보호 |
| E. 복구 | 이전 앱 버전으로 전환할 수 있으나 새 스키마·데이터는 남아 있음 | 앱 rollback과 schema/data recovery의 차이, 데이터 검증 주체 |
| F. 종료 | process·DB가 응답하지만 사용자 SLI가 아직 불안정함 | RTO 종료 조건, 연속 관찰 창, 복구 완료 선언 담당자 |

각 의사결정에서 `관찰된 사실`, `가설`, `아직 모르는 것`, `누가 승인했는지`, `다음 안전 행동`, `중단 조건`을 구분합니다. 진행자는 대답을 정답으로 채우지 않고 어떤 근거가 필요한지 질문합니다. 잘못된 가설을 즉시 부끄럽게 만들지 말고 증거로 갱신합니다.

## 격리 lab 또는 승인된 staging — 범위 제한

Q25–Q29를 완료한 뒤에만 진행합니다. 최초 학습은 각 카드의 loopback·network-none 실험을 그대로 독립 검증하는 데서 끝내도 됩니다. 통합 실험이 필요하면 새 non-production 환경, synthetic data, 접근 범위·모니터링·중단/복구 책임자가 명시되어 있어야 합니다.

1. Q25 기준으로 버전 artifact와 rollback point를 식별하고, 승인된 readiness·사용자 기능 검사를 준비합니다.
2. Q26 기준으로 migration 단계와 구·신 앱 호환성을 확인합니다. 데이터 삭제·contract는 훈련에 포함하지 않습니다.
3. Q27 기준으로 timeout·retry 요청 식별자를 추적하고 duplicate operation 여부를 합성 데이터에서 검증합니다.
4. Q28 기준으로 동일 UTC time window의 사용자 SLI와 server·database 관측을 수집합니다. 부하·오류 주입은 승인한 범위와 중단 상한 안에서만 합니다.
5. Q29 기준으로 역할·권한을 최소화합니다. 권한 부족은 사전 승인된 escalation 경로를 통해 해결하고, 우회 계정이나 superuser 공유로 훈련을 진행하지 않습니다.
6. 합의된 정상 기준을 지속적으로 통과하고 synthetic data를 검증한 뒤에만 facilitator가 종료를 선언합니다.

실제 서비스 stack이나 자동 fault injector를 저장소가 제공한다고 가정하지 않습니다. 승인되지 않은 staging 환경, 개인 PC 밖의 서비스, production은 이 지침에서 절대 대상으로 삼지 않습니다.

## 평가 rubric — 증거로 판정

각 항목을 `증거 있음`, `일부 증거`, `미확인`으로 팀이 판정합니다. 점수 합계만으로 production 준비가 되었다고 결론 내리지 않습니다.

| 역량 | 증거 있음이라고 말하기 위한 기준 | 판정 |
|---|---|---|
| 영향 범위 | 사용자 SLI·요청 종류·시간대를 출처와 함께 제시함 | |
| 가설 구분 | 사실과 가설을 분리하고, 다음 관측이 가설을 어떻게 가르는지 설명함 | |
| 안전 변경 | artifact·schema 호환성·승인·rollback 경로를 확인하고 중단 조건을 지킴 | |
| 요청 정합성 | timeout을 성공/실패로 단정하지 않고 중복·누락 event를 대조함 | |
| 데이터 복구 | 실제 승인 데이터 범위와 복구 결과를 owner가 검증함 | |
| 접근 통제 | 최소 권한을 유지하고 secret·권한 escalation을 기록함 | |
| 서비스 복구 | process health가 아니라 합의한 사용자 SLI와 안정 창을 확인함 | |
| 협업 | IC·기술 담당·observer가 action, 시각, 결정, 불확실성을 기록함 | |
| 개선 | 구체적 owner·기한·재시험 기준이 있는 action item을 만듦 | |

어느 한 항목이라도 `미확인`이면 해당 부분은 역량 완료가 아니라 **다음 학습 목표**입니다. 훈련 결과는 해당 scenario·환경·팀에 한정되며 다른 장애나 production 환경으로 일반화하지 않습니다.

## 사후 검토와 완료 조건

blameless review에서 timeline과 증거를 대조하고, 탐지·진단·승인·복구·검증 중 지연된 지점을 분석합니다. 개선 항목마다 담당자, 완료 시점, 검증 가능한 재시험을 지정합니다.

- [ ] tabletop과 실제 명령 실행을 구분하고 scope·승인·중단 기준을 기록함
- [ ] 배포·schema·요청 멱등성·관측·권한 증거를 하나의 timeline으로 연결함
- [ ] 실제 데이터 복구 결과와 서비스 SLI를 각 owner가 독립 검증함
- [ ] 해결되지 않은 항목을 성공으로 포장하지 않고 미확인으로 남김
- [ ] 수정 항목·책임자·기한·재훈련 시나리오를 정함
- [ ] production 장애 주입은 이 카드의 기본 실습에 포함되지 않음을 확인함