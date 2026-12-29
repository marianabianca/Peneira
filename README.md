# Peneira

Organize fotos e vídeos no Android 11 ou superior. Deslize para a **esquerda** para marcar um arquivo ou para a **direita** para mantê-lo. Antes de enviar qualquer item à lixeira, você pode conferir a seleção.

![Ícone do Peneira e variações temáticas](Peneira-icones.svg)

## Novidades da versão 0.15

A tela inicial reúne a pasta escolhida, os filtros e a quantidade de arquivos que faltam revisar. O botão **Revisar agora** ou **Continuar revisão** fica fixo na parte inferior, mesmo quando você rola a página.

- **Sua revisão** mostra a pasta e os filtros atuais. Toque em **Pasta** para escolher um álbum ou em **Filtros** para ajustar o tipo de mídia, o período e a ordem dos arquivos.
- **Espaço recuperado** mostra a estimativa acumulada e dá acesso às estatísticas. O espaço que você ainda pode liberar aparece separadamente no carrossel.
- **Tema** permite escolher entre **Sistema**, **Claro** e **Escuro**. Toque no sol ou na lua no topo da tela. A interface combina superfícies neutras com as cores dinâmicas do Material You em aparelhos compatíveis.

## Como iniciar uma revisão

Em **Pasta**, toque na capa ou no nome de um álbum para selecioná-lo. A seta inicia a revisão daquele álbum. Use **Diretórios** para incluir subpastas ou **Aleatório** para revisar até 30 itens pendentes de todos os álbuns, respeitando o tipo de mídia e o período escolhidos.

Para revisar primeiro os arquivos que mais ocupam espaço, abra **Filtros**, escolha **Maiores primeiro** em **Ordem** e toque em **Concluir**.

### Atalhos do carrossel

Deslize o cartão no topo da tela ou toque nos pontos para alternar entre os quatro resumos.

| Resumo | O que mostra |
| --- | --- |
| **Espaço a liberar** | Tamanho total dos arquivos marcados. Toque em **Ver marcados** para conferir a seleção. |
| **Novos na semana** | Arquivos adicionados desde segunda-feira que ainda aguardam revisão. Toque para revisar esse grupo. |
| **Sem revisão** | Todos os arquivos pendentes da galeria. Toque para iniciar a revisão. |
| **Espaço da galeria** ou **Espaço da pasta** | Tamanho das fotos e dos vídeos da galeria ou da pasta selecionada, incluindo subpastas se você usou **Diretórios**. |

Os atalhos **Novos na semana** e **Sem revisão** consideram toda a galeria acessível ao app, independentemente da pasta, do período e do tipo selecionados na tela inicial.

No menu de três pontos ao lado de **Sua revisão**, você pode selecionar mais fotos e vídeos ou rever os itens mantidos no filtro atual.

## Durante a revisão

- **Prévia** — Amplie fotos, reproduza vídeos ou toque em uma miniatura para antecipar um arquivo sem decidir sobre os anteriores.
- **Marcar e manter** — Use os botões ou deslize para os lados. Toque em **Desfazer** várias vezes para voltar pelas decisões disponíveis.
- **Pular** — Deixe o arquivo pendente para revisar depois.
- **Mover** — Toque em **Gerenciar** para escolher os atalhos da faixa inferior. Salve e toque em uma pasta para mover o arquivo atual. Remover um atalho preserva a pasta e seus arquivos.
- **Prosseguir** — Confira os arquivos marcados e use **Retirar** para remover um item da seleção antes de confirmar o envio à lixeira.

## Lixeira e espaço recuperado

Marcar um arquivo ou enviá-lo à lixeira ainda pode deixar o espaço ocupado. Abra a **Lixeira** no topo da tela inicial para consultar os arquivos enviados pelo Peneira que continuam acessíveis. **Esvaziar a lixeira exclui os arquivos definitivamente.** Para restaurar itens, use a lixeira da galeria do celular.

O Peneira estima o espaço recuperado com base nos registros de mídia disponíveis no Android (`MediaStore`). Itens na lixeira ficam pendentes até que o app consiga verificar a remoção.

## Estatísticas

Toque em **Estatísticas** para consultar o ritmo de revisão, as decisões por categoria, o perfil de limpeza e o melhor mês. Abra **Detalhes** para ver os critérios de cálculo.

- O ritmo aparece após cinco decisões cronometradas.
- O melhor mês é o de maior espaço recuperado. Em caso de empate, vence o mês com mais sessões.
- O registro de sessões, os totais mensais e a contagem de movimentações separada dos itens mantidos começaram na versão 0.12.

## Privacidade

O Peneira trabalha com as fotos e os vídeos locais aos quais você concedeu acesso. As decisões ficam armazenadas no aparelho. O app não tem integração com o Google Fotos.

## Compilar e instalar no Windows

Configure o JDK 17 e o Android SDK com a plataforma 35. Defina `JAVA_HOME` e `ANDROID_HOME` e abra a raiz do projeto no VS Code. Para gerar o APK de depuração, use o PowerShell.

```powershell
.\gradlew.bat assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/app-debug.apk`. Para instalá-lo, conecte o celular com a depuração USB autorizada e execute o comando abaixo. Para atualizar uma instalação existente, use a mesma chave de assinatura.

```powershell
.\gradlew.bat installDebug
```

## Testes

Os arquivos de [checks](checks/) verificam a seleção de álbuns, a fila de revisão e as estatísticas. Para rodá-los fora do Android, você precisa dos comandos `kotlinc` e `java` disponíveis no terminal. Execute o bloco abaixo na raiz do projeto.

```powershell
$src = "app/src/main/java/br/pessoal/galeria"
$jar = Join-Path $env:TEMP "peneira-checks.jar"
kotlinc "$src/Albums.kt" "$src/ReviewDeck.kt" "$src/ReviewStats.kt" checks/AlbumCheck.kt checks/ReviewDeckCheck.kt checks/StatisticsCheck.kt -include-runtime -d $jar
if ($LASTEXITCODE -ne 0) { throw "Falha ao compilar as verificações." }

foreach ($check in "AlbumCheckKt", "ReviewDeckCheckKt", "StatisticsCheckKt") {
    java -cp $jar "br.pessoal.galeria.$check"
    if ($LASTEXITCODE -ne 0) { throw "Falha em $check" }
}
```

Para testar a lixeira e a movimentação de arquivos no aparelho, use cópias descartáveis de fotos e vídeos.
