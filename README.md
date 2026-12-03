# NotaSafe

Aplicativo Android **100% Kotlin + Jetpack Compose + Material 3** para leitura local de cupons fiscais (**CameraX + ML Kit OCR On-Device**) e controle financeiro pessoal com **Biometria (`BiometricPrompt`)**, **WorkManager (`@HiltWorker`)**, **Notificações Android 13+** e **gráfico Donut em Compose `Canvas`**.

Desenvolvido como segundo pilar de portfólio Android (nível Pleno), complementando o **CâmbioPulse** com foco em **recursos nativos do sistema operacional**, **arquitetura multi-módulo** e **privacidade 100% offline (sem permissão `INTERNET`)**.

---

## Funcionalidades

- **Scanner de Notas Fiscais (CameraX + Photo Picker + ML Kit OCR):** captura cupom pela câmera ou seleciona foto da galeria sem permissão de armazenamento; reconhece o texto localmente e extrai estabelecimento, valor total (`BigDecimal`), data e categoria sugerida pelo motor `ReceiptTextParser`.
- **Dashboard Mensal com Gráfico Donut (`Canvas`):** resumo mensal por categoria desenhado nativamente em Compose `Canvas`, com navegação entre meses, busca com `debounce(300ms)` e filtros por categoria.
- **Exclusão com "Desfazer":** remoção segura com `Snackbar` oferecendo restauração imediata (inclusive reagendando o lembrete caso a conta estivesse pendente).
- **Lembretes de Vencimento (`WorkManager` + `@HiltWorker`):** agenda notificações locais privadas (`VISIBILITY_PRIVATE`) para contas pendentes, tratando a permissão `POST_NOTIFICATIONS` no Android 13+.
- **Cofre Biométrico & Segurança (`FLAG_SECURE` + LGPD):** bloqueio opcional por biometria/PIN (`BiometricPrompt` + Jetpack DataStore), proteção de capturas via `FLAG_SECURE`, descarte imediato das fotos após OCR e exclusão total dos dados locais.

---

## Arquitetura em 3 Camadas dentro do Sandbox

```mermaid
flowchart TB
    subgraph SANDBOX["Android Application Sandbox (Zero permissão INTERNET · Sem Backup · FLAG_SECURE)"]
        subgraph L1["1. Apresentação & Recursos Nativos"]
            app[":app<br/>MainActivity (FragmentActivity), BiometricGate, FLAG_SECURE, HiltWorkerFactory"]
            fScan[":feature:scanner<br/>CameraX + Photo Picker + ML Kit OCR On-Device"]
            fExp[":feature:expenses<br/>Dashboard + Donut Canvas + Form + WorkManager + LGPD"]
        end

        subgraph L2["2. Domínio (Kotlin JVM Puro)"]
            cModel[":core:model<br/>Expense (BigDecimal), ReceiptTextParser, MonthlySummary, ExpenseValidator"]
        end

        subgraph L3["3. Dados Locais"]
            cDb[":core:database<br/>Room SQLite (centavos Long) + Jetpack DataStore"]
        end

        app --> fScan
        app --> fExp
        app --> cDb
        fScan --> cModel
        fExp --> cModel
        fExp --> cDb
        cDb --> cModel
    end
```

### Fluxo OCR → Revisão → Room → WorkManager

```mermaid
flowchart LR
    A["CameraX (cache privado)<br/>ou Photo Picker"] --> B["ML Kit Text Recognition<br/>(100% On-Device)"]
    B -->|"finally: apaga foto temp"| C["ReceiptTextParser<br/>(Kotlin Puro)"]
    C --> D["ExpenseFormScreen<br/>(Revisão pré-preenchida)"]
    D --> E["Room Database<br/>(centavos em Long)"]
    D -->|"Conta com vencimento"| F["WorkManager (@HiltWorker)<br/>Notificação Android 13+"]
```

---

## Decisões Técnicas (ADRs)

1. **Zero permissão `INTERNET`:** garantia técnica no nível do sistema operacional de que dados financeiros pessoais e cupons nunca deixam o dispositivo. Veja [PRIVACY.md](PRIVACY.md) e [SECURITY.md](SECURITY.md).
2. **Descarte imediato de fotos temporárias:** arquivos gravados pelo CameraX no `cacheDir` são removidos em bloco `finally` logo após a leitura OCR.
3. **Valores salvos em centavos (`Long`) no Room e manipulados como `BigDecimal` no domínio:** elimina erros de precisão binária e permite somas exatas no SQLite.
4. **Biometria opcional com `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`:** evita bloquear avaliadores em emuladores recém-criados e oferece fallback nativo para PIN/padrão.
5. **Testes em JVM sem emulador para o motor de cupons:** o `ReceiptTextParser` vive no módulo JVM puro `:core:model`, permitindo validar 10 cenários reais de cupons fiscais brasileiros em milissegundos.

---

## Stack Tecnológica

- **Linguagem & Build:** Kotlin 2.1.20 · Gradle Kotlin DSL · Version Catalog (`libs.versions.toml`) · KSP
- **UI:** Jetpack Compose · Material 3 (Light/Dark + Dynamic Color) · Compose `Canvas` · Navigation Compose *type-safe*
- **Recursos Nativos:** CameraX · Android Photo Picker · Google ML Kit Text Recognition · WorkManager + `@HiltWorker` · AndroidX Biometric · Notificações (`VISIBILITY_PRIVATE`)
- **Dados & Estado:** Hilt · Coroutines · `StateFlow` (UDF) · Room · Jetpack DataStore Preferences
- **Testes & Qualidade:** JUnit 4 · `kotlinx-coroutines-test` · Turbine · Fakes em memória · Detekt (`MagicNumber` ativo) · GitHub Actions

---

## Como Executar e Testar

```powershell
# Análise estática (regras Kotlin, Compose e MagicNumber)
.\gradlew.bat detekt

# Testes unitários JVM (parser de cupons, validadores e ViewModels com Turbine)
.\gradlew.bat testDebugUnitTest :core:model:test

# Build do APK de debug
.\gradlew.bat assembleDebug
```

---

## Capturas de Tela

| Dashboard Mensal (Donut Canvas) | Scanner de Notas (CameraX + OCR) |
| :---: | :---: |
| ![Dashboard](screenshots/Screenshot_20261203_145525.png) | ![Scanner](screenshots/Screenshot_20261203_145653.png) |

| Formulário / Revisão de Despesa | Cofre Biométrico & Configurações |
| :---: | :---: |
| ![Formulário](screenshots/Screenshot_20261203_145714.png) | ![Cofre](screenshots/Screenshot_20261203_145851.png) |
