// Guia da app ReceiptAI em PowerPoint.
//
// Este programa cria o ficheiro docs/projeto/ReceiptAI_Guia_da_App.pptx a partir das
// capturas de ecrã que estão em docs/screenshots (geradas pelos testes da app).
//
// Como usar:
//   cd apresentacao
//   npm install          (só da primeira vez)
//   npm run guia         (ou: node guia.cjs)
//
// Quando os ecrãs da app mudarem, basta gerar as capturas outra vez
// (./gradlew recordRoborazziDebug) e voltar a correr este programa.

const fs = require("fs");
const path = require("path");
const JSZip = require("jszip"); // para reescrever o ficheiro .pptx (que é um ZIP)
const React = require("react");
const { renderToStaticMarkup } = require("react-dom/server");
const md = require("react-icons/md"); // os mesmos ícones Material que a app usa
const sharp = require("sharp"); // para tratar imagens (cantos redondos, ícones em PNG)
const pptxgen = require("pptxgenjs");

// ---------- Caminhos ----------
const RAIZ = path.join(__dirname, "..");
const CAPTURAS = path.join(RAIZ, "docs", "screenshots");
const LOGOTIPO = path.join(RAIZ, "docs", "projeto", "ReceiptAI_logo.png");
const SAIDA = path.join(RAIZ, "docs", "projeto", "ReceiptAI_Guia_da_App.pptx");

// ---------- Cores (as mesmas da app, ver README) ----------
// No pptxgenjs as cores escrevem-se SEM o "#".
const COR = {
  verde: "1E9E5A", // botões da app
  verdeEscuro: "167A46", // fundo do cartão final (texto branco lê-se bem)
  verdeClaro: "D3F0E0", // círculos dos ícones
  fundo: "E8F7EF", // fundo dos ecrãs da app
  branco: "FFFFFF", // cartões
  texto: "12304A", // azul-escuro do texto e do logótipo
  suave: "4F6476", // texto secundário
};

// Tamanho do diapositivo: 13,33 × 7,5 polegadas (16:9, o mesmo do pitch).
const LARGURA = 13.333;

// ---------- Ajudas ----------

/**
 * Desenha um ícone Material numa imagem PNG (o PowerPoint não lê os ícones do React diretamente).
 * Devolve a imagem e um texto alternativo (o que um leitor de ecrã diz em vez da imagem).
 */
async function icone(nome, cor, alt) {
  const svg = renderToStaticMarkup(React.createElement(md[nome], { color: `#${cor}`, size: 256 }));
  const png = await sharp(Buffer.from(svg)).png().toBuffer();
  return { data: "image/png;base64," + png.toString("base64"), alt };
}

/** Lê uma captura de ecrã e arredonda-lhe os cantos, como o ecrã de um telemóvel. */
async function ecraArredondado(ficheiro) {
  const imagem = sharp(path.join(CAPTURAS, ficheiro));
  const { width, height } = await imagem.metadata();
  const raio = Math.round(width * 0.09);
  const mascara = Buffer.from(
    `<svg width="${width}" height="${height}"><rect width="${width}" height="${height}" rx="${raio}" ry="${raio}"/></svg>`,
  );
  const png = await imagem.composite([{ input: mascara, blend: "dest-in" }]).png().toBuffer();
  return { data: "image/png;base64," + png.toString("base64"), proporcao: width / height };
}

/** Sombra suave. É uma função porque o pptxgenjs altera o objeto que recebe: cada forma precisa do seu. */
const sombra = (opacidade = 0.12) => ({ type: "outer", color: COR.texto, opacity: opacidade, blur: 8, offset: 2, angle: 90 });

/**
 * Um telemóvel: a moldura azul-escura e a captura de ecrã lá dentro.
 * (x, y) é o canto de cima à esquerda da moldura; alturaEcra é a altura da captura.
 */
function telemovel(slide, ecra, alt, x, y, alturaEcra) {
  const margem = 0.1; // espessura da moldura
  const larguraEcra = alturaEcra * ecra.proporcao;
  slide.addShape("roundRect", {
    objectName: "Moldura do telemóvel",
    x, y, w: larguraEcra + 2 * margem, h: alturaEcra + 2 * margem,
    rectRadius: 0.36,
    fill: { color: COR.texto },
    shadow: sombra(0.25),
  });
  slide.addImage({
    objectName: "Ecrã da app",
    data: ecra.data, altText: alt,
    x: x + margem, y: y + margem, w: larguraEcra, h: alturaEcra,
  });
  return larguraEcra + 2 * margem; // largura total, útil para centrar
}

/** Ícone dentro de um círculo verde-claro (o "motivo" que se repete no guia). */
function iconeEmCirculo(slide, imagem, x, y, diametro, corCirculo = COR.verdeClaro) {
  slide.addShape("ellipse", { objectName: "Círculo do ícone", x, y, w: diametro, h: diametro, fill: { color: corCirculo } });
  const lado = diametro * 0.56;
  slide.addImage({ objectName: "Ícone", data: imagem.data, altText: imagem.alt, x: x + (diametro - lado) / 2, y: y + (diametro - lado) / 2, w: lado, h: lado });
}

/**
 * Guarda o .pptx. Um .pptx é um ficheiro ZIP com XML lá dentro. O pptxgenjs põe no ZIP
 * entradas vazias para as pastas, e o OneDrive e o Google Drive às vezes não abrem
 * ficheiros assim. Por isso copiamos só os ficheiros para um ZIP novo.
 */
async function guardarSemPastas(pres, destino) {
  const original = await JSZip.loadAsync(await pres.write({ outputType: "nodebuffer" }));
  const limpo = new JSZip();
  for (const [nome, entrada] of Object.entries(original.files)) {
    if (!entrada.dir) limpo.file(nome, await entrada.async("nodebuffer"), { createFolders: false });
  }
  fs.writeFileSync(destino, await limpo.generateAsync({ type: "nodebuffer", compression: "DEFLATE" }));
}

/** Texto simples (com isTextBox para os leitores de ecrã o lerem como texto). */
function texto(slide, conteudo, opcoes) {
  slide.addText(conteudo, { isTextBox: true, margin: 0, fontFace: "Calibri", color: COR.texto, valign: "top", ...opcoes });
}

// ---------- O programa ----------

async function main() {
  const pres = new pptxgen();
  pres.layout = "LAYOUT_WIDE";
  pres.title = "ReceiptAI · Guia da app";
  pres.author = "Duarte Graça, Jari Sliz, Gustavo Pontes";
  pres.theme = { headFontFace: "Arial", bodyFontFace: "Calibri" }; // as mesmas letras do pitch

  // --- Ícones (Material, os mesmos da app) ---
  const ic = {};
  // chave: [nome do ícone Material, texto alternativo]
  const nomes = {
    camara: ["MdOutlineCameraAlt", "Câmara"], ficheiro: ["MdOutlineUploadFile", "Ficheiro"],
    link: ["MdOutlineLink", "Link"], mao: ["MdOutlineEditNote", "Escrever à mão"],
    estatisticas: ["MdOutlineBarChart", "Gráfico"], registos: ["MdOutlineReceiptLong", "Recibo"],
    receitas: ["MdOutlineRestaurantMenu", "Talheres"], despensa: ["MdOutlineKitchen", "Frigorífico"],
    lista: ["MdOutlineShoppingCart", "Carrinho de compras"], dica: ["MdOutlineLightbulb", "Lâmpada"],
    visto: ["MdOutlineCheckCircle", "Visto"], seta: ["MdArrowForward", "Seta"],
  };
  for (const [chave, [nome, alt]] of Object.entries(nomes)) ic[chave] = await icone(nome, COR.verde, alt);
  ic.instalarBranco = await icone("MdOutlineInstallMobile", COR.branco, "Instalar no telemóvel");

  // --- Layouts (as "molduras" de cada tipo de diapositivo) ---
  // A capa: fundo branco e o título num marcador de posição.
  pres.defineSlideMaster({
    title: "CAPA",
    background: { color: COR.branco },
    objects: [
      { placeholder: { options: { name: "title", type: "title", x: 0.7, y: 3.2, w: 5.8, h: 0.8, fontFace: "Arial", fontSize: 40, bold: true, color: COR.texto, align: "left", valign: "middle", margin: 0 }, text: "" } },
    ],
  });
  // O conteúdo: fundo verde-claro, título e subtítulo no mesmo sítio em todos, rodapé e número.
  pres.defineSlideMaster({
    title: "CONTEUDO",
    background: { color: COR.fundo },
    objects: [
      { placeholder: { options: { name: "title", type: "title", x: 0.6, y: 0.5, w: 8.3, h: 0.75, fontFace: "Arial", fontSize: 36, bold: true, color: COR.texto, align: "left", valign: "middle", margin: 0 }, text: "" } },
      { placeholder: { options: { name: "subtitulo", type: "body", x: 0.6, y: 1.3, w: 8.3, h: 0.45, fontFace: "Calibri", fontSize: 18, color: COR.suave, valign: "top", margin: 0 }, text: "" } },
      { text: { text: "ReceiptAI · Guia da app", options: { x: 0.6, y: 7.0, w: 4, h: 0.3, fontFace: "Calibri", fontSize: 10, color: COR.suave, margin: 0 } } },
    ],
    slideNumber: { x: 12.13, y: 7.0, w: 0.6, h: 0.3, fontFace: "Calibri", fontSize: 10, color: COR.suave, align: "right" },
  });

  const novoDiapositivo = (layout, seccao, titulo, subtitulo) => {
    const slide = pres.addSlide({ masterName: layout, sectionTitle: seccao });
    slide.addText(titulo, { placeholder: "title" });
    if (subtitulo) slide.addText(subtitulo, { placeholder: "subtitulo" });
    return slide;
  };

  // =====================================================================
  // 1. Capa
  // =====================================================================
  pres.addSection({ title: "Início" });
  {
    const slide = novoDiapositivo("CAPA", "Início", "Guia da app");
    slide.addImage({ objectName: "Logótipo", path: LOGOTIPO, altText: "ReceiptAI: o teu frigorífico sabe o que falta", x: 0.7, y: 1.2, w: 5.6, h: 5.6 * (357 / 1234) });
    texto(slide, "Como usar a ReceiptAI, ecrã a ecrã", { x: 0.7, y: 4.05, w: 5.8, h: 0.45, fontSize: 20, color: COR.suave });
    texto(slide, "Duarte Graça · Jari Sliz · Gustavo Pontes", { x: 0.7, y: 5.2, w: 5.8, h: 0.35, fontSize: 16, bold: true });
    texto(slide, "Desafio Empreendedor – Cria, Resolve, Convence!", { x: 0.7, y: 5.6, w: 5.8, h: 0.3, fontSize: 14, color: COR.suave });

    slide.addShape("ellipse", { objectName: "Círculo de fundo", x: 6.9, y: 0.75, w: 6.0, h: 6.0, fill: { color: COR.fundo } });
    const inicio = await ecraArredondado("1_inicio.png");
    const alturaEcra = 5.6;
    const largura = alturaEcra * inicio.proporcao + 0.2;
    telemovel(slide, inicio, "Ecrã Início da app", 9.9 - largura / 2, 0.85, alturaEcra);

    slide.addNotes(
      "Olá! Somos o Duarte, o Jari e o Gustavo. Hoje vamos mostrar a app ReceiptAI por dentro: " +
      "como se adicionam recibos e o que a app faz com eles. A ideia é simples: o teu frigorífico sabe o que falta. " +
      "Vamos ver tudo ecrã a ecrã.",
    );
  }

  // =====================================================================
  // 2. O que a app faz (7 cartões)
  // =====================================================================
  {
    const slide = novoDiapositivo("CONTEUDO", "Início", "O que a app faz", "Sete partes: duas para pôr recibos na app e cinco que os usam.");
    const cartoes = [
      [ic.camara, "Tirar foto", "Lê o recibo de papel com a câmara."],
      [ic.ficheiro, "Inserir ficheiros", "PDF, CSV, XML, ZIP e mais."],
      [ic.estatisticas, "Estatísticas", "Quanto gastas por semana, mês e ano."],
      [ic.registos, "Registos", "Todas as compras, produto a produto."],
      [ic.receitas, "Receitas", "O que podes cozinhar com o que tens."],
      [ic.despensa, "Despensa", "Validades e avisos antes de estragar."],
      [ic.lista, "Lista de compras", "Sugere o que já está a acabar."],
    ];
    const espaco = 0.3;
    const w = (LARGURA - 1.2 - 3 * espaco) / 4; // 4 cartões por linha
    const h = 2.15;
    cartoes.forEach(([imagem, nome, descricao], i) => {
      const linha = i < 4 ? 0 : 1;
      const coluna = linha === 0 ? i : i - 4;
      const inicioLinha = linha === 0 ? 0.6 : 0.6 + (w + espaco) / 2; // a 2.ª linha (3 cartões) fica centrada
      const x = inicioLinha + coluna * (w + espaco);
      const y = 2.05 + linha * (h + espaco);
      slide.addShape("roundRect", { objectName: `Cartão ${nome}`, x, y, w, h, rectRadius: 0.15, fill: { color: COR.branco }, shadow: sombra() });
      iconeEmCirculo(slide, imagem, x + 0.3, y + 0.3, 0.7);
      texto(slide, nome, { x: x + 0.3, y: y + 1.1, w: w - 0.6, h: 0.4, fontSize: 20, bold: true });
      texto(slide, descricao, { x: x + 0.3, y: y + 1.5, w: w - 0.6, h: 0.55, fontSize: 15, color: COR.suave });
    });
    slide.addNotes(
      "A app tem sete partes principais. As duas primeiras servem para pôr recibos na app: tirar uma foto ou inserir ficheiros. " +
      "As outras cinco usam esses recibos: as Estatísticas mostram quanto gastas, os Registos guardam todas as compras, " +
      "as Receitas sugerem o que cozinhar, a Despensa avisa das validades e a Lista de compras sabe o que está a acabar. " +
      "Vamos ver uma de cada vez.",
    );
  }

  // =====================================================================
  // 3. Adicionar um recibo (as 4 maneiras)
  // =====================================================================
  pres.addSection({ title: "Adicionar recibos" });
  {
    const slide = novoDiapositivo("CONTEUDO", "Adicionar recibos", "Adicionar um recibo", "No Início, toca em Importar recibo e escolhe uma de quatro maneiras.");
    const maneiras = [
      [ic.ficheiro, "Escolher ficheiros", "Um ou vários: PDF, imagem, CSV, JSON, XML, HTML, TXT ou ZIP."],
      [ic.camara, "Digitalizar com a câmara", "Tira uma foto ao recibo de papel."],
      [ic.link, "Colar link (URL)", "Um recibo online: PDF, imagem ou página web."],
      [ic.mao, "Escrever à mão", "Os produtos um a um, com sugestões do histórico."],
    ];
    maneiras.forEach(([imagem, nome, descricao], i) => {
      const y = 2.0 + i * 0.92;
      iconeEmCirculo(slide, imagem, 0.6, y, 0.62);
      texto(slide, nome, { x: 1.45, y: y - 0.02, w: 6.9, h: 0.35, fontSize: 20, bold: true });
      texto(slide, descricao, { x: 1.45, y: y + 0.34, w: 6.9, h: 0.3, fontSize: 15, color: COR.suave });
    });
    dica(slide, ic.dica, "Um recibo chegou por e-mail? No e-mail ou no browser, usa Partilhar e escolhe a ReceiptAI.");
    await telemovelDireita(slide, "8_importar_menu.png", "Menu Como queres adicionar o recibo? aberto no Início");
    slide.addNotes(
      "Tudo começa no botão verde Importar recibo, no ecrã Início. Ao tocar, abre este menu com quatro maneiras: " +
      "escolher ficheiros, digitalizar com a câmara, colar o link de um recibo online, ou escrever à mão. " +
      "E se o recibo chegar por e-mail, basta partilhá-lo com a ReceiptAI. Nos próximos dois diapositivos vemos a câmara e os ficheiros.",
    );
  }

  // =====================================================================
  // 4 a 10. Um diapositivo por funcionalidade: telemóvel à direita e 3 passos à esquerda
  // =====================================================================
  const funcionalidades = [
    {
      seccao: "Adicionar recibos",
      titulo: "Tirar foto ao recibo",
      subtitulo: "Do papel para a app, sem escrever nada.",
      ecra: "8_importar_foto.png",
      alt: "Ecrã Rever recibo com os produtos lidos de uma foto",
      passos: [
        ["Toca em Importar recibo", "É o botão verde no topo do Início."],
        ["Escolhe Digitalizar com a câmara", "O scanner encontra o recibo, corta-o e endireita-o."],
        ["Revê e toca em Guardar", "Confirma a loja, a data, os produtos e os preços."],
      ],
      dica: "A foto é lida no próprio telemóvel: funciona sem Internet e a imagem não sai do telemóvel.",
      notas:
        "A maneira mais rápida é a câmara. Tocas em Importar recibo, escolhes Digitalizar com a câmara e apontas para o recibo de papel. " +
        "O scanner corta e endireita a imagem, e a app lê a loja, a data, os produtos e os preços. " +
        "Antes de guardar aparece o ecrã Rever recibo, onde podes corrigir um produto ou um preço; em Ver o texto lido vês o que a câmara leu. " +
        "A leitura é feita no próprio telemóvel: não precisa de Internet e a foto não sai do telemóvel.",
    },
    {
      seccao: "Adicionar recibos",
      titulo: "Inserir ficheiros",
      subtitulo: "Recibos que já tens no telemóvel: um ficheiro, vários ou um ZIP.",
      ecra: "8_importar_ficheiros.png",
      alt: "Ecrã Rever recibo com o resumo de um ficheiro ZIP",
      passos: [
        ["Toca em Escolher ficheiros", "Está no menu Importar recibo."],
        ["Seleciona um ou vários", "Podes misturar tipos, ou escolher um ZIP com tudo lá dentro."],
        ["Lê o resumo e guarda", "A app diz quantos ficheiros leu, quais ignorou e que receitas juntou."],
      ],
      etiquetas: { titulo: "Formatos", lista: ["PDF", "Imagem", "CSV", "JSON", "XML", "HTML", "TXT", "ZIP"] },
      notas:
        "Se já tens os recibos no telemóvel, tocas em Escolher ficheiros. Podes escolher um ficheiro, vários de uma vez, ou um ZIP com tudo lá dentro. " +
        "A app aceita PDF, imagens, CSV, JSON, faturas eletrónicas em XML, HTML e texto. " +
        "No fim mostra um resumo: neste exemplo leu 5 de 7 ficheiros, ignorou 2 que não eram recibos e ainda juntou 3 receitas que vinham no ZIP. " +
        "Depois é só rever e guardar.",
    },
    {
      seccao: "Usar a app",
      titulo: "Estatísticas",
      subtitulo: "Quanto gastas e o que compras mais.",
      ecra: "2_estatisticas_mes.png",
      alt: "Ecrã Estatísticas com o gasto de novembro e um gráfico de barras",
      passos: [
        ["Escolhe Semana, Mês ou Ano", "As setas mudam para o período anterior ou seguinte."],
        ["Compara com o período anterior", "Vês o total, a diferença em % e a média por compra."],
        ["Explora o gráfico", "Arrasta o dedo para ver cada recibo. Em Linha atual escolhes barras, reta ou curva."],
      ],
      dica: "Mais abaixo, Mais compradas mostra os produtos que compras mais vezes.",
      notas:
        "Com os recibos guardados, as Estatísticas mostram quanto gastaste nesta semana, neste mês ou neste ano. " +
        "Aqui vemos novembro: 79 euros em 5 compras, menos 30 por cento do que no mês anterior. " +
        "No gráfico podes arrastar o dedo para ver cada recibo e abri-lo nos Registos, e em Linha atual escolhes barras, reta ou curva. " +
        "Mais abaixo estão os produtos que compras mais vezes.",
    },
    {
      seccao: "Usar a app",
      titulo: "Registos",
      subtitulo: "Todas as compras guardadas, com o preço de cada produto.",
      ecra: "3_registos.png",
      alt: "Ecrã Registos com uma compra aberta e os seus produtos",
      passos: [
        ["Procura uma loja ou um produto", "Escreve na barra de pesquisa, no topo."],
        ["Toca numa compra", "Abre a lista dos produtos, com a quantidade e o preço."],
        ["Apaga o que estiver errado", "Apagar compra tira a compra e os seus produtos."],
      ],
      dica: "As compras estão agrupadas por mês, com o total de cada mês ao lado.",
      notas:
        "Os Registos são o histórico de todas as compras, agrupadas por mês. " +
        "Ao tocar numa compra abre-se a lista dos produtos, com a quantidade e o preço de cada um. " +
        "A barra de pesquisa encontra uma loja ou um produto, e se uma compra estiver errada podes apagá-la.",
    },
    {
      seccao: "Usar a app",
      titulo: "Receitas",
      subtitulo: "Ideias com o que tens em casa.",
      ecra: "4_receitas.png",
      alt: "Ecrã Receitas com os filtros de dieta e uma receita aberta",
      passos: [
        ["Toca em O que posso cozinhar?", "A app compara as receitas com os ingredientes da despensa."],
        ["Filtra por refeição e por dieta", "Pequeno-almoço, lanche, almoço… e as dietas em baixo."],
        ["Abre uma receita", "Vês o que tens, o que falta e os passos. O que falta vai para a lista."],
      ],
      etiquetas: { titulo: "Dietas", lista: ["Diabéticos", "Ginásio", "Sem glúten", "Sem lactose", "Vegetariano"] },
      notas:
        "Nas Receitas, o botão O que posso cozinhar? compara as receitas com o que tens na despensa e mostra as que consegues fazer. " +
        "No ecrã já se tocou nele: diz que há 11 receitas com o que tens em casa, e o botão passa a Ver todas as receitas. " +
        "Podes filtrar por refeição e por dieta: diabéticos, ginásio, sem glúten, sem lactose ou vegetariano. " +
        "Em cada receita vês os ingredientes que tens, os que faltam e os passos. O que faltar vai com um toque para a lista de compras. " +
        "E com o botão Nova receita podes juntar as tuas.",
    },
    {
      seccao: "Usar a app",
      titulo: "Despensa",
      subtitulo: "O que tens em casa e quando acaba o prazo.",
      ecra: "5_despensa.png",
      alt: "Ecrã Despensa com os ingredientes e as validades",
      passos: [
        ["Os recibos enchem a despensa", "Cada alimento entra com uma validade estimada."],
        ["Vê o que está a acabar", "A vermelho o que já expirou, a amarelo o que expira em breve."],
        ["Mantém a lista em dia", "O calendário muda a validade e o visto marca como usado."],
      ],
      dica: "Todos os dias a app avisa do que está a chegar ao fim do prazo, para não deitares comida fora.",
      notas:
        "Cada alimento dos recibos entra na Despensa com uma validade estimada. " +
        "Os que já expiraram aparecem a vermelho e os que expiram em breve a amarelo. " +
        "Com o calendário mudas a data, e com o visto marcas o ingrediente como usado. Em Adicionar juntas um ingrediente à mão. " +
        "Todos os dias a app envia um aviso com o que está a chegar ao fim do prazo.",
    },
    {
      seccao: "Usar a app",
      titulo: "Lista de compras",
      subtitulo: "A app aprende o que compras e lembra-te do que falta.",
      ecra: "5_lista_compras.png",
      alt: "Separador Lista de compras com as sugestões automáticas",
      passos: [
        ["Vê as Sugestões automáticas", "Produtos que costumas comprar e que já devem estar a acabar."],
        ["Junta-os à lista", "Toca em + num produto, ou em Adicionar todas."],
        ["Escreve o que faltar", "Em Novo produto, a app sugere o que já compraste."],
      ],
      dica: "Na loja, marca cada produto que compras e no fim toca em Limpar comprados.",
      notas:
        "A Lista de compras aprende com os teus recibos. Se compras maçãs mais ou menos a cada dez dias e a última vez foi há dezanove, a app sugere-as. " +
        "Tocas em mais para juntar um produto, ou em Adicionar todas. Também podes escrever um produto, e a app sugere o que já compraste. " +
        "Na loja vais marcando o que compras e no fim limpas os comprados.",
    },
  ];

  let seccaoAtual = "Adicionar recibos";
  for (const f of funcionalidades) {
    // Quando a secção muda (de "Adicionar recibos" para "Usar a app"), cria-se a nova secção.
    if (f.seccao !== seccaoAtual) {
      pres.addSection({ title: f.seccao });
      seccaoAtual = f.seccao;
    }
    const slide = novoDiapositivo("CONTEUDO", f.seccao, f.titulo, f.subtitulo);
    passos(slide, f.passos);
    if (f.dica) dica(slide, ic.dica, f.dica);
    if (f.etiquetas) etiquetas(slide, f.etiquetas.titulo, f.etiquetas.lista);
    await telemovelDireita(slide, f.ecra, f.alt);
    slide.addNotes(f.notas);
  }

  // =====================================================================
  // 11. Final: do recibo ao jantar + como instalar
  // =====================================================================
  pres.addSection({ title: "Fim" });
  {
    const slide = novoDiapositivo("CONTEUDO", "Fim", "Do recibo ao jantar", "Um recibo entra na app e ela trata do resto.");
    const etapas = [
      [ic.camara, "Importa", "Foto, ficheiros, link ou à mão."],
      [ic.visto, "Revê e guarda", "Confirma os produtos e os preços."],
      [ic.estatisticas, "Acompanha", "Estatísticas, Registos e Despensa."],
      [ic.receitas, "Cozinha e compra", "Receitas e Lista de compras."],
    ];
    const espaco = 0.45;
    const w = (LARGURA - 1.2 - 3 * espaco) / 4;
    etapas.forEach(([imagem, nome, descricao], i) => {
      const x = 0.6 + i * (w + espaco);
      const y = 2.05;
      slide.addShape("roundRect", { objectName: `Etapa ${nome}`, x, y, w, h: 2.3, rectRadius: 0.15, fill: { color: COR.branco }, shadow: sombra() });
      iconeEmCirculo(slide, imagem, x + 0.3, y + 0.3, 0.7);
      texto(slide, nome, { x: x + 0.3, y: y + 1.15, w: w - 0.6, h: 0.4, fontSize: 20, bold: true });
      texto(slide, descricao, { x: x + 0.3, y: y + 1.55, w: w - 0.6, h: 0.55, fontSize: 15, color: COR.suave });
      if (i < etapas.length - 1) {
        slide.addImage({ objectName: "Seta", data: ic.seta.data, altText: ic.seta.alt, x: x + w + (espaco - 0.32) / 2, y: y + 1.0, w: 0.32, h: 0.32 });
      }
    });

    // Cartão verde: como experimentar a app.
    const y = 4.85;
    slide.addShape("roundRect", { objectName: "Cartão Experimenta", x: 0.6, y, w: LARGURA - 1.2, h: 1.6, rectRadius: 0.15, fill: { color: COR.verdeEscuro }, shadow: sombra() });
    iconeEmCirculo(slide, ic.instalarBranco, 0.95, y + 0.4, 0.8, COR.verde);
    texto(slide, "Experimenta no teu Android", { x: 2.05, y: y + 0.3, w: 10.2, h: 0.45, fontSize: 22, bold: true, color: COR.branco });
    texto(slide, "Em github.com/jari101/ReceiptIA/releases, descarrega o ficheiro .apk mais recente e toca em Instalar (Android 8 ou mais recente).", {
      x: 2.05, y: y + 0.8, w: 10.2, h: 0.55, fontSize: 16, color: COR.branco,
    });

    slide.addNotes(
      "Resumindo: um recibo entra na app por foto, ficheiro, link ou à mão. Tu revês e guardas. " +
      "A partir daí a app trata do resto: estatísticas, registos, despensa, receitas e lista de compras. " +
      "Para experimentar, basta descarregar o APK na página Releases do GitHub e instalá-lo num Android 8 ou mais recente. " +
      "Na primeira vez, o botão Experimentar com dados de exemplo enche a app com três meses de compras. Obrigado! Alguma pergunta?",
    );
  }

  await guardarSemPastas(pres, SAIDA);
  console.log("Criado:", path.relative(RAIZ, SAIDA));

  // ---------- Ajudas que usam o "pres" e os ícones (por isso estão aqui dentro) ----------

  /** Os 3 passos numerados, com uma linha a ligar os círculos. */
  function passos(slide, lista) {
    const topo = 2.05;
    const distancia = 1.15;
    const diametro = 0.62;
    slide.addShape("line", {
      objectName: "Linha dos passos",
      x: 0.6 + diametro / 2, y: topo + diametro / 2, w: 0, h: distancia * (lista.length - 1),
      line: { color: COR.verdeClaro, width: 3 },
    });
    lista.forEach(([titulo, descricao], i) => {
      const y = topo + i * distancia;
      slide.addText(String(i + 1), {
        objectName: `Passo ${i + 1}`, shape: "ellipse",
        x: 0.6, y, w: diametro, h: diametro, fill: { color: COR.verde },
        fontFace: "Arial", fontSize: 20, bold: true, color: COR.branco, align: "center", valign: "middle", margin: 0,
      });
      texto(slide, titulo, { x: 1.45, y: y - 0.02, w: 6.9, h: 0.38, fontSize: 20, bold: true });
      texto(slide, descricao, { x: 1.45, y: y + 0.36, w: 6.9, h: 0.55, fontSize: 15, color: COR.suave });
    });
  }

  /** Cartão branco com uma lâmpada e uma dica, no fundo do diapositivo. */
  function dica(slide, imagem, frase) {
    const y = 5.75;
    slide.addShape("roundRect", { objectName: "Cartão Dica", x: 0.6, y, w: 7.9, h: 0.95, rectRadius: 0.15, fill: { color: COR.branco }, shadow: sombra() });
    iconeEmCirculo(slide, imagem, 0.8, y + 0.17, 0.6);
    texto(slide, [
      { text: "Dica: ", options: { bold: true } },
      { text: frase },
    ], { x: 1.6, y: y + 0.12, w: 6.7, h: 0.7, fontSize: 15, valign: "middle" });
  }

  /** Uma fila de "etiquetas" (formatos de ficheiro, dietas…), como os filtros da app. */
  function etiquetas(slide, titulo, lista) {
    const y = 5.75;
    texto(slide, titulo, { x: 0.6, y, w: 3, h: 0.3, fontSize: 15, bold: true, color: COR.suave });
    let x = 0.6;
    for (const nome of lista) {
      const w = 0.42 + nome.length * 0.105; // largura aproximada para o texto caber
      slide.addText(nome, {
        objectName: `Etiqueta ${nome}`, shape: "roundRect", rectRadius: 0.2,
        x, y: y + 0.4, w, h: 0.42, fill: { color: COR.branco }, line: { color: COR.verdeClaro, width: 1 },
        fontFace: "Calibri", fontSize: 14, bold: true, color: COR.texto, align: "center", valign: "middle", margin: 0,
      });
      x += w + 0.15;
    }
  }

  /** O telemóvel à direita, em cima de um círculo verde-claro. */
  async function telemovelDireita(slide, ficheiro, alt) {
    const ecra = await ecraArredondado(ficheiro);
    const alturaEcra = 5.9;
    const largura = alturaEcra * ecra.proporcao + 0.2;
    const x = LARGURA - 0.75 - largura;
    const centroX = x + largura / 2;
    slide.addShape("ellipse", { objectName: "Círculo de fundo", x: centroX - 2.15, y: 3.7 - 2.15, w: 4.3, h: 4.3, fill: { color: COR.verdeClaro } });
    telemovel(slide, ecra, alt, x, 0.65, alturaEcra);
  }
}

main().catch((erro) => {
  console.error(erro);
  process.exit(1);
});
