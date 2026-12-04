# Fronteira

App Android que avisa quando você chega a **5 km de um país fora da zona de roaming da UE** e sugere passar os dados móveis para outro SIM, escolhido previamente.

**Baixar:** [última versão (Fronteira.apk)](https://github.com/praharj2020/fronteira-sim/releases/latest/download/Fronteira.apk)

## O que faz

- Vigia em segundo plano a partir do momento em que o telefone liga, sem precisar de abrir o app. Fica uma notificação mínima e silenciosa, que o Android exige.
- Usa um mapa de fronteiras guardado no telefone (Natural Earth, ~150 KB), que funciona sem internet. O GPS adapta-se à distância: longe de fronteiras só consulta a cada 15 min.
- Também deteta quando o telefone se liga a **uma rede estrangeira** ou a **uma rede de barco/avião** (MCC 901), mesmo sem GPS.
- O aviso tem um botão **"Trocar SIM de dados"** que abre a gestão de SIM do sistema (no Samsung, o "Gestor de cartões SIM"). Quando você volta, o aviso desaparece se a troca foi feita.
- Ao regressar à zona, sugere voltar ao SIM principal.
- **Auto-atualização:** verifica as Releases deste repositório 2x por dia, confirma o SHA-256 e a assinatura e instala. No Android 12+, a partir da 2.ª atualização a instalação é feita sem confirmação.

"Zona" = UE-27 + Islândia, Noruega e Liechtenstein. Ficam fora, entre outros: Suíça, Reino Unido, Gibraltar, Andorra, Mónaco, São Marinho, Balcãs fora da UE, Turquia, Ucrânia, Moldávia e Marrocos (Ceuta/Melilla).

## Limitação do Android

Apps comuns **não podem** trocar o SIM de dados nem desligar os dados móveis. Para isso é preciso a permissão `MODIFY_PHONE_STATE`, que só apps de sistema ou de operadora têm. Por isso o app avisa e leva você ao ecrã certo, onde a troca fica a um toque.

## Publicar uma nova versão

1. Faça commit das alterações em `main`. O workflow **Build** compila um APK de teste.
2. Crie uma tag, por exemplo `git tag v1.0.1 && git push --tags`, ou use **Actions → Release → Run workflow**.
3. O workflow **Release** gera o `Fronteira.apk` assinado e publica a Release. Os telefones atualizam-se sozinhos.

A assinatura usa `signing/release.p12`, protegido pelo secret `SIGNING_PASSWORD`. **Não perca essa senha:** sem ela, as novas versões não conseguem atualizar o app já instalado.

## Estrutura

| Pasta | Conteúdo |
|---|---|
| `geo/` | `BorderIndex` (distância à fronteira, offline) e `Zone` (países com roaming incluído) |
| `monitor/` | `MonitorService` (serviço em segundo plano), `AlertEngine` (regras), notificações, arranque no boot |
| `telephony/` | Lista de SIM, rede atual e o atalho para a gestão de SIM |
| `update/` | Auto-atualização pelo GitHub Releases |
| `ui/` | Ecrã em Jetpack Compose (Material 3, tema claro) |
| `tools/` | Scripts que geraram `borders.json` e que testam o cálculo de distâncias |
