# Peneira

Organize fotos e vídeos locais no Android 11 ou superior. Deslize para a esquerda para marcar um item e para a direita para manter. Confira a seleção antes de enviar arquivos à lixeira do Android.

![Ícone do Peneira e variações temáticas](Peneira-icones.svg)

## Recursos da versão 0.14

- Filtros por pasta, período e tipo de mídia, com ordenação por data ou tamanho.
- Álbuns com capa, progresso e atalho para revisar até 30 itens pendentes em ordem aleatória.
- Atalhos para revisar arquivos novos da semana e todos os itens pendentes.
- Zoom nas fotos, reprodução de vídeos e histórico de decisões com vários níveis de desfazer.
- Miniaturas dos próximos itens, visualização ampliada e atalhos de pasta personalizados.
- Movimentação entre pastas e lixeira limitada aos arquivos enviados pelo aplicativo.
- Cores do Material You, temas claro e escuro e ícone adaptativo.
- Página de estatísticas com ritmo de revisão, decisões por categoria, perfil de limpeza e melhor mês.

Em **Pasta**, toque na capa ou no nome do álbum para selecionar apenas os arquivos daquela pasta. A seta inicia a revisão. Use **Diretórios** para incluir subpastas. **Aleatório** considera todos os álbuns e respeita os filtros de tipo e período.

Durante a revisão, toque em **Gerenciar** para escolher quais pastas aparecem na faixa inferior. Salve os atalhos e toque em uma pasta para solicitar a movimentação do arquivo atual. Desmarcar um atalho não altera a pasta. O menu também permite mover para outros destinos.

Toque em uma miniatura para antecipar um item sem decidir sobre os anteriores. **Pular** deixa o item pendente para depois. **Marcar** adiciona à seleção e **Prosseguir** abre a conferência antes do envio à lixeira.

Na tela inicial, toque em **Estatísticas** no cartão de espaço recuperado. Toque em **Detalhes** para consultar os critérios. As sessões, as movimentações separadas dos itens mantidos e os totais mensais começam na versão 0.12. O ritmo aparece após cinco decisões cronometradas. O melhor mês é aquele com mais espaço recuperado, com desempate pelo número de sessões.

A estimativa de espaço recuperado depende da visibilidade dos itens no MediaStore. Arquivos ainda na lixeira ficam pendentes. As decisões são armazenadas no aparelho. O aplicativo não integra o Google Fotos.

## Compilar no Windows

Configure o JDK 17 e o Android SDK com a plataforma 35. Defina JAVA_HOME e ANDROID_HOME e abra esta pasta no VS Code. No PowerShell, execute os comandos abaixo.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
```

O primeiro comando gera `app/build/outputs/apk/debug/app-debug.apk`. O segundo instala o aplicativo em um dispositivo conectado com depuração USB autorizada. Para atualizar uma instalação existente, use a mesma chave de assinatura.

## Testes

Os arquivos Kotlin de `checks/` verificam os álbuns, a revisão e as estatísticas. Compile-os com `Albums.kt`, `ReviewDeck.kt` e `ReviewStats.kt` em `app/src/main/java/br/pessoal/galeria/` e execute as três funções main. Para validar ações de lixeira e movimentação no aparelho, use cópias descartáveis de fotos e vídeos.
