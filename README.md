# Fronteira

App Android que avisa quando você chega a **5 km de um país fora da zona de roaming da UE** e sugere passar os dados móveis para outro SIM, escolhido previamente.

**Baixar:** [última versão (Fronteira.apk)](https://github.com/praharj2020/fronteira-sim-releases/releases/latest/download/Fronteira.apk)

## O que faz

- Vigia em segundo plano a partir do momento em que o telefone liga, sem precisar de abrir o app. Fica uma notificação mínima e silenciosa, que o Android exige.
- Usa um mapa de fronteiras guardado no telefone (Natural Earth, ~150 KB), que funciona sem internet. O GPS adapta-se à distância: longe de fronteiras só consulta a cada 15 min.
- Também deteta quando o telefone se liga a **uma rede estrangeira** ou a **uma rede de barco/avião** (MCC 901), mesmo sem GPS.
- O aviso tem um botão **"Trocar SIM de dados"** que abre a gestão de SIM do sistema (no Samsung, o "Gestor de cartões SIM"). Quando você volta, o aviso desaparece se a troca foi feita.
- Ao regressar à zona, sugere voltar ao SIM principal.
- **Definições** (ícone de engrenagem): chave on/off do app, SIM de viagem, distância do aviso, atualizações e uma lista de **eSIMs de viagem** (nome, link, valor, plano, países, notas). As eSIMs guardadas aparecem no ecrã principal e no aviso ("Ver eSIMs") quando se aproxima de uma fronteira.
- **Auto-atualização:** verifica 2x por dia as Releases do repositório público `praharj2020/fronteira-sim-releases` (que só tem os APKs; o código fica privado aqui), confirma o SHA-256 e a assinatura e instala. No Android 12+, a partir da 2.ª atualização a instalação é feita sem confirmação.

"Zona" = UE-27 + Islândia, Noruega e Liechtenstein. Ficam fora, entre outros: Suíça, Reino Unido, Gibraltar, Andorra, Mónaco, São Marinho, Balcãs fora da UE, Turquia, Ucrânia, Moldávia e Marrocos (Ceuta/Melilla).

## Limitação do Android

Apps comuns **não podem** trocar o SIM de dados nem desligar os dados móveis. Para isso é preciso a permissão `MODIFY_PHONE_STATE`, que só apps de sistema ou de operadora têm. Por isso o app avisa e leva você ao ecrã certo, onde a troca fica a um toque.

## Publicar uma nova versão

Basta fazer push para `main`. O workflow **Build & Release**:
1. compila o APK assinado com a versão `1.0.<n.º da compilação>`;
2. cria a Release neste repositório e em `praharj2020/fronteira-sim-releases` (público), de onde os telefones se atualizam;
3. grava o resultado e o fim do log no branch `ci-status`.

Secrets necessários (Settings → Secrets and variables → Actions):

| Secret | Para quê |
|---|---|
| `SIGNING_PASSWORD` | Senha de `signing/release.p12`. **Não a perca:** sem ela, as novas versões não conseguem atualizar o app já instalado. |
| `RELEASES_TOKEN` | Token do GitHub (fine-grained) com permissão *Contents: Read and write* só em `fronteira-sim-releases`. |

Se faltar algum dos dois, o APK é compilado mas não é publicado.

## Estrutura

| Pasta | Conteúdo |
|---|---|
| `geo/` | `BorderIndex` (distância à fronteira, offline) e `Zone` (países com roaming incluído) |
| `monitor/` | `MonitorService` (serviço em segundo plano), `AlertEngine` (regras), notificações, arranque no boot |
| `telephony/` | Lista de SIM, rede atual e o atalho para a gestão de SIM |
| `update/` | Auto-atualização pelo GitHub Releases |
| `ui/` | Ecrã em Jetpack Compose (Material 3, tema claro) |
| `tools/` | Scripts que geraram `borders.json` e que testam o cálculo de distâncias |
