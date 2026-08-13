# Hana Omni-Connect API

해외 거래소·브로커에 한국 주식 시장 데이터, 뉴스·공시 인텔리전스, 주문 제한 신호, 세무 문서 검증을 제공하는 B2B API 서버다. 실제 주문·체결·정산·환전과 최종투자자 계정·원장은 협력사 시스템이 관리한다.

![Hana Omni-Connect API 소개](https://raw.githubusercontent.com/Hana-harmony/.github/main/images/1.png)

운영 모니터링, Discord 알림, Grafana 접속과 필수 secret은 [docs/OBSERVABILITY.md](docs/OBSERVABILITY.md)를 따른다.

## 한눈에 보기

![Hana Omni-Connect API 패키지](https://raw.githubusercontent.com/Hana-harmony/.github/main/images/14.png)

2026년 7월 현재 다음 운영 경로를 제공한다.

- **한국 증시 인텔리전스**: Naver News·OpenDART 원문을 영속 작업 큐에서 수집하고, Hana Montana AI의 종목 연결·감성·중요도·시장영향·What/Why/Impact·전문 번역이 품질 gate를 통과한 경우에만 발행한다.
- **실시간 시장 데이터**: KIS·KRX·환율을 결합해 종목 검색, 현재가, 호가, 일봉·분봉 차트, 외국인 보유 예측, VI·상하한가·거래정지 기반 주문 제한 신호를 제공한다.
- **글로벌 세무 자동화**: 거주자 증명서·아포스티유·제한세율 적용신청서를 검증하고, 승인된 신청 건을 공식 PDF 좌표 계약과 연결한다.
- **B2B 운영 기반**: 협력사별 API key와 HMAC-SHA256 서명, nonce 재사용 방지, rate limit, 포털 RBAC, 감사 로그와 관측 가능성을 함께 운영한다.

## 서비스 구성과 책임

| 저장소 | 책임 |
| --- | --- |
| [Hanah-OmniLens-API](https://github.com/Hana-harmony/Hanah-OmniLens-API) | KIS·KRX·환율·뉴스·공시 수집, 데이터 정규화, Hana Montana AI 호출, 협력사 REST/WebSocket 제공 |
| [Hannah-Montana-AI](https://github.com/Hana-harmony/Hannah-Montana-AI) | `Hana Montana AI(KF-DeBERTa + K-FNSPID)` 뉴스·공시 NLP, 번역, 금융 용어 해설, 글로벌 피어, 외국인 보유 예측, 세무 OCR·규칙 추론 |
| [Stock-exchange-BE](https://github.com/Hana-harmony/Stock-exchange-BE) | 사용자·계좌·관심종목·모의 원장·알림·세무 신청 상태와 FE용 API |
| [Stock-exchange-FE](https://github.com/Hana-harmony/Stock-exchange-FE) | Flutter iOS/Android 영어 MTS 화면 |

![Hana Harmony 시스템 아키텍처](https://raw.githubusercontent.com/Hana-harmony/.github/main/images/40.png)

## 핵심 기능 01. 한국 증시 인텔리전스

![한국 증시 인텔리전스 DFD](https://raw.githubusercontent.com/Hana-harmony/.github/main/images/42.png)

## 핵심 기능 02. 실시간 종목 스크리너

![거래 제한 종목 스크리너 DFD](https://raw.githubusercontent.com/Hana-harmony/.github/main/images/43.png)

## 핵심 기능 03. 글로벌 세무 처리 자동화

![글로벌 세무 처리 자동화 DFD](https://raw.githubusercontent.com/Hana-harmony/.github/main/images/44.png)

## 문서

- [아키텍처](docs/ARCHITECTURE.md)
- [API 표준](docs/API_STANDARD.md)
- [운영](docs/OPERATIONS.md)
- [배포](docs/DEPLOYMENT.md)
- [보안](docs/SECURITY.md)
- [테스트](docs/TESTING.md)
- [기능 분류와 책임](docs/FEATURE_CLASSIFICATION.md)
- [구현 기록](docs/IMPLEMENTATION_LOG.md)
