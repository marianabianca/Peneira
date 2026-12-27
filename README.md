# Peneira

Organize fotos e vídeos locais no Android 11 ou superior. Deslize para a esquerda para marcar um item e para a direita para manter. Confira a seleção antes de enviar arquivos à lixeira do Android.

![Ícone do Peneira e variações temáticas](Peneira-icones.svg)

## Recursos da versão 0.11

- Filtros por pasta, período e tipo de mídia, com ordenação por data ou tamanho.
- Atalhos para revisar arquivos novos da semana e todos os itens pendentes.
- Zoom nas fotos, reprodução de vídeos e histórico de decisões com vários níveis de desfazer.
- Movimentação entre pastas e lixeira limitada aos arquivos enviados pelo aplicativo.
- Cores do Material You, temas claro e escuro e ícone adaptativo.

A estimativa de espaço recuperado depende da visibilidade dos itens no MediaStore. Arquivos ainda na lixeira ficam pendentes. As decisões são armazenadas no aparelho. O aplicativo não integra o Google Fotos.

## Compilar no Windows

Configure o JDK 17 e o Android SDK com a plataforma 35. Defina JAVA_HOME e ANDROID_HOME e abra esta pasta no VS Code. No PowerShell, execute os comandos abaixo.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
```

O primeiro comando gera `app/build/outputs/apk/debug/app-debug.apk`. O segundo instala o aplicativo em um dispositivo conectado com depuração USB autorizada. Para atualizar uma instalação existente, use a mesma chave de assinatura.

## Testes

O arquivo `checks/ReviewDeckCheck.kt` contém verificações da fila de revisão, dos filtros e do histórico. Compile-o junto com `app/src/main/java/br/pessoal/galeria/ReviewDeck.kt` e execute a função main. Para validar ações de lixeira e movimentação no aparelho, use cópias descartáveis de fotos e vídeos.
