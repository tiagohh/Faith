# MedicamentosApp — Instruções para o Claude

## Comando "atualiza tudo"

Quando o usuário disser **"atualiza tudo"**, execute estas ações na ordem:

1. **Atualiza o alucard.txt** (`c:/Users/tiago/Workspace/Faith/alucard.txt`):
   - Adiciona uma nova entrada na seção "HISTÓRICO DE SESSÕES" com a data atual
   - Descreve em detalhe o que foi feito na sessão: funcionalidades adicionadas, bugs corrigidos, testes criados/corrigidos, decisões técnicas tomadas, problemas encontrados e como foram resolvidos
   - Atualiza qualquer seção que ficou desatualizada (ex: contagem de testes, dispositivos testados)

2. **Atualiza os arquivos de memória** em `C:\Users\tiago\.claude\projects\c--Users-tiago-Workspace-Faith\memory\`:
   - Cria ou atualiza arquivos de memória relevantes (user, feedback, project, reference)
   - Registra preferências do usuário descobertas na sessão
   - Registra decisões técnicas importantes
   - Registra feedbacks dados (o que funcionou, o que não funcionou)

3. **Confirma** o que foi atualizado

## Contexto do Projeto

App Android de lembretes de remédios criado em situação de emergência real para uso pessoal do usuário.

### Prioridades
- Alarmes SEMPRE devem disparar (usar AlarmManager.setAlarmClock)
- App totalmente offline, sem telemetria ou rede
- Testes extensivos são obrigatórios

### Ambiente de desenvolvimento
- Sem Android Studio — usar Gradle CLI + ADB direto
- JDK: `C:\Program Files\Eclipse Adoptium\jdk-17.0.18.8-hotspot`
- Android SDK: `C:\android-sdk`
- Gradle: `C:\gradle\gradle-8.2\bin\gradle.bat`
- Rodar testes: `gradle test` (unitários) e `gradle connectedAndroidTest` (dispositivo)

### Dispositivos testados
- Motorola Edge 30 Fusion — Android 14 (serial: ZF5237TK29)

### Arquivos de rastreamento
- `alucard.txt` — documentação completa do projeto (gitignored)
- `C:\Users\tiago\.claude\projects\c--Users-tiago-Workspace-Faith\memory\` — memória do Claude
