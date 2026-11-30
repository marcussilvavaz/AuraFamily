package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable

/**
 * Categorias principais da Central "Como Usar o Omni".
 */
enum class OmniGuideCategory(
    val id: String,
    val label: String,
    val emoji: String
) {
    ALL("ALL", "Tudo", "✨"),
    HUB("HUB", "Hub & Início", "🏠"),
    AGENDA_VOICE("AGENDA_VOICE", "Agenda & Voz", "🎙️"),
    FINANCES("FINANCES", "Finanças & Invest.", "💳"),
    HEALTH("HEALTH", "Saúde & Vacinas", "🩺"),
    MURAL_SHOPPING("MURAL_SHOPPING", "Mural & Compras", "🛒"),
    DIARY("DIARY", "Diário Privado", "📔"),
    SYSTEM("SYSTEM", "IA, Cores & Backup", "⚙️");

    companion object {
        fun fromId(id: String?): OmniGuideCategory {
            return entries.firstOrNull { it.id == id } ?: ALL
        }
    }
}

/**
 * Destinos diretos acionados pelo botão "Abrir agora →" em cada card do Guia.
 */
enum class OmniGuideDestination {
    HUB,
    AGENDA,
    VOICE_COMMAND,
    FINANCES_SUMMARY,
    FINANCES_BANKS,
    FINANCES_GOALS,
    FINANCES_INVESTMENTS,
    HEALTH_ROUTINE,
    HEALTH_DOCUMENTS,
    HEALTH_CONSULTATIONS_VACCINES,
    MURAL_SHOPPING,
    DIARY,
    PROFILE_GEMINI_KEY,
    PROFILE_COLOR_STUDIO,
    PROFILE_BACKUP,
    OPEN_AI_STUDIO_WEB
}

/**
 * Chaves de módulos opcionais usadas para adaptar automaticamente o Guia ao perfil do membro.
 */
object OmniGuideOptionalFlag {
    const val PREGNANCY = "PREGNANCY"
    const val DIABETES = "DIABETES"
    const val BLOOD_PRESSURE = "BLOOD_PRESSURE"
    const val PAIN_FATIGUE = "PAIN_FATIGUE"
    const val INVESTMENTS = "INVESTMENTS"
}

@Immutable
data class OmniGuideTopic(
    val id: String,
    val category: OmniGuideCategory,
    val emoji: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val quickTip: String,
    val keywords: List<String>,
    val actionLabel: String = "Abrir agora →",
    val destination: OmniGuideDestination,
    val requiredModuleFlag: String? = null,
    val isFeaturedAiKeyGuide: Boolean = false
)

/**
 * Dicas rápidas exibidas apenas na primeira visita a cada módulo (100% local).
 */
enum class OmniFirstVisitTipId(
    val key: String,
    val title: String,
    val message: String,
    val targetGuideCategory: OmniGuideCategory
) {
    HUB(
        key = "hub",
        title = "💡 Bem-vindo ao seu Hub!",
        message = "Recolha os cards que não está usando (o app salva seu jeito), ative o Modo Dia Corrido se precisar de foco e use '+' ou o Microfone no topo.",
        targetGuideCategory = OmniGuideCategory.HUB
    ),
    FINANCES(
        key = "finances",
        title = "💳 Dica rápida de Finanças",
        message = "Toque em qualquer banco para abrir a página exclusiva dele. Use 'Renda Base' só no Plano 60/20/20 e o Leitor IA para Pix, boletos e extratos.",
        targetGuideCategory = OmniGuideCategory.FINANCES
    ),
    HEALTH_DOCS(
        key = "health_docs",
        title = "🩺 Saúde & Documentos IA",
        message = "Cada pessoa ativa seus próprios módulos de saúde. Escaneie pedidos médicos de várias folhas/PDF, acompanhe Vacinas do Bebê e gere PDF para WhatsApp.",
        targetGuideCategory = OmniGuideCategory.HEALTH
    ),
    MURAL_SHOPPING(
        key = "mural_shopping",
        title = "🛒 Compras & Recados da Família",
        message = "Itens de Compras ficam separados por corredor com Memória de Preços e Cupom Fiscal; Recados ficam organizados por prioridade e prazo.",
        targetGuideCategory = OmniGuideCategory.MURAL_SHOPPING
    ),
    VOICE_COMMAND(
        key = "voice_command",
        title = "🎙️ Dica do Comando de Voz",
        message = "Fale compras pagas ('Gastei 30 na padaria') para debitar em Finanças, ou diga 'Ainda vou pagar' para agendar na Agenda sem mexer no saldo agora.",
        targetGuideCategory = OmniGuideCategory.AGENDA_VOICE
    )
}

/**
 * Persistência 100% local (SharedPreferences) para controle de dicas de primeira visita.
 */
object OmniGuidePrefs {
    private const val PREFS_NAME = "omni_local_guide_tips_prefs"
    private const val PREFIX_SEEN_TIP = "seen_first_visit_tip_"

    fun hasSeenTip(context: Context, tipId: OmniFirstVisitTipId): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("$PREFIX_SEEN_TIP${tipId.key}", false)
    }

    fun markTipSeen(context: Context, tipId: OmniFirstVisitTipId) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("$PREFIX_SEEN_TIP${tipId.key}", true).apply()
    }

    fun resetAllFirstVisitTips(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        OmniFirstVisitTipId.entries.forEach { tip ->
            editor.remove("$PREFIX_SEEN_TIP${tip.key}")
        }
        editor.apply()
    }
}

/**
 * Utilitário 100% local e seguro para compartilhar o link oficial do Omni
 * reutilizando exatamente os constantes configurados no AppUpdateManager.kt.
 * NUNCA inclui código de família, e-mail, dados pessoais ou chave API.
 */
object OmniShareHelper {
    const val AI_STUDIO_API_KEY_URL = "https://aistudio.google.com/apikey"

    val officialApkDownloadUrl: String
        get() = AppReleaseMetadata.GITHUB_DEFAULT_APK_DOWNLOAD_URL

    val officialReleasesPageUrl: String
        get() = AppReleaseMetadata.GITHUB_RELEASES_LATEST_PAGE_URL

    fun buildSafeWhatsAppShareText(): String {
        return buildString {
            append("✨ Conheça o Omni — nosso app completo de Família, Agenda, Finanças, Saúde e Listas!\n\n")
            append("📲 Baixar o APK oficial sempre atualizado (Android):\n")
            append(officialApkDownloadUrl)
            append("\n\n🌐 Página de lançamentos:\n")
            append(officialReleasesPageUrl)
            append("\n\n💡 Nota rápida: se o Android pedir, basta permitir a instalação de apps desconhecidos para este arquivo.")
        }
    }

    fun shareOmniApp(context: Context): Boolean {
        return runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Omni — Baixe a versão oficial para Android")
                putExtra(Intent.EXTRA_TEXT, buildSafeWhatsAppShareText())
            }
            val chooser = Intent.createChooser(sendIntent, "Compartilhar o Omni").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun copyDownloadLink(context: Context): Boolean {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            val clip = ClipData.newPlainText("Link oficial do Omni", officialApkDownloadUrl)
            clipboard.setPrimaryClip(clip)
            true
        }.getOrDefault(false)
    }

    fun openGoogleAiStudioApiKeyPage(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AI_STUDIO_API_KEY_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

/**
 * Conteúdo centralizado e modular da Central "Como Usar o Omni".
 * Fácil de expandir a cada atualização sem alterar a lógica da tela.
 */
object OmniGuideCatalog {

    val featuredAiGuideTopic = OmniGuideTopic(
        id = "guide_ai_gemini_free",
        category = OmniGuideCategory.SYSTEM,
        emoji = "🤖",
        title = "Como ativar a IA gratuita (Chave API Gemini)",
        summary = "Libere leitura de documentos médicos, PDF/extrato bancário, cupom fiscal, Carta de Apoio, vacinas do bebê e busca de proventos — 100% gratuito para uso pessoal/familiar.",
        steps = listOf(
            "1. Toque no botão 'Abrir Google AI Studio' abaixo e entre com sua conta Google.",
            "2. Toque em 'Create API Key' (Criar chave de API) e selecione um projeto gratuito.",
            "3. Copie o código gerado (começa com 'AIza...') e volte para o Omni.",
            "4. Toque em 'Ir para Chave API no Perfil', cole a chave e salve para sincronizar com a família."
        ),
        quickTip = "A IA nunca roda em segundo plano nem gera cobranças inesperadas: ela só atua quando você toca em botões de leitura ou análise.",
        keywords = listOf("ia", "gemini", "chave", "api", "gratuita", "ai studio", "aistudio", "leitor", "extrato", "cupom"),
        actionLabel = "Ir para Chave API no Perfil",
        destination = OmniGuideDestination.PROFILE_GEMINI_KEY,
        isFeaturedAiKeyGuide = true
    )

    val allTopics: List<OmniGuideTopic> = listOf(
        // 1) PRIMEIROS PASSOS & HUB
        OmniGuideTopic(
            id = "guide_hub_basics",
            category = OmniGuideCategory.HUB,
            emoji = "🏠",
            title = "Primeiros Passos & Hub Inteligente",
            summary = "Organiza seu resumo do dia com cards recolhíveis que lembram seu estado, atalhos do topo e foco imediato.",
            steps = listOf(
                "Toque no título de qualquer card do Hub para expandir ou recolher; o Omni salva exatamente como você deixou.",
                "Use o botão 'Dia Corrido / Foco' no topo do Hub para esconder distrações e focar só no essencial de hoje.",
                "No cabeçalho superior, o botão '+' cria qualquer item na hora e o Microfone abre o Comando de Voz em 1 toque."
            ),
            quickTip = "Você pode escolher quais cards aparecem no Hub e mudar a ordem deles em Perfil → 4. Montar Meu Hub.",
            keywords = listOf("hub", "inicio", "cards", "recolher", "recolhivel", "dia corrido", "foco", "criar", "mais", "microfone"),
            destination = OmniGuideDestination.HUB
        ),

        // 2) AGENDA & COMANDO DE VOZ
        OmniGuideTopic(
            id = "guide_voice_commands",
            category = OmniGuideCategory.AGENDA_VOICE,
            emoji = "🎙️",
            title = "Comando de Voz: Pago Agora vs. Ainda Vou Pagar",
            summary = "Transforma frases faladas em despesas, receitas, tarefas, itens do mercado ou notas no diário em segundos.",
            steps = listOf(
                "Despesa já paga ('Gastei 35 reais na farmácia no Nubank'): lança direto em Finanças e abate do saldo do banco.",
                "Conta futura ('Ainda vou pagar 180 de luz dia 15'): agenda com alarme na Agenda e só debita quando você concluir.",
                "Compras e recados ('Adicionar leite e pão na lista de compras'): envia direto para o corredor certo do Mural."
            ),
            quickTip = "Você também pode digitar ou testar os chips de exemplo dentro do painel de voz caso esteja em um lugar silencioso.",
            keywords = listOf("voz", "microfone", "comando", "falar", "ainda vou pagar", "despesa", "gastei", "agenda", "alarme"),
            actionLabel = "Abrir Voz agora →",
            destination = OmniGuideDestination.VOICE_COMMAND
        ),
        OmniGuideTopic(
            id = "guide_agenda_alarms",
            category = OmniGuideCategory.AGENDA_VOICE,
            emoji = "📅",
            title = "Agenda Familiar & Alarmes Exatos",
            summary = "Controla compromissos individuais ou da família com repetição, duração, checklists e alarmes exatos mesmo com tela bloqueada.",
            steps = listOf(
                "Escolha entre visão Compacta ou Completa e filtre por membro usando as cores da família.",
                "Ative o alarme ao criar a tarefa; se o Android pedir, autorize 'Alarmes Exatos' no aviso discreto.",
                "Para tarefas sem hora marcada, use a Caixa de Entrada da Agenda e puxe para o dia quando quiser."
            ),
            quickTip = "Quando uma tarefa tem 'Gerar despesa ao concluir' ativo, marcar como feita já lança o gasto automaticamente em Finanças.",
            keywords = listOf("agenda", "tarefa", "alarme", "notificacao", "soneca", "calendario", "compromisso"),
            destination = OmniGuideDestination.AGENDA
        ),

        // 3) FINANÇAS, BANCOS, EMPRÉSTIMOS & INVESTIMENTOS
        OmniGuideTopic(
            id = "guide_finances_banks",
            category = OmniGuideCategory.FINANCES,
            emoji = "🏦",
            title = "Bancos, Saldo Negativo, Renda Base 60/20/20 & Faturas",
            summary = "Gerencie contas bancárias, cartões parcelados, transferências, saldo negativo e orçamento 60/20/20 sem misturar totais.",
            steps = listOf(
                "Toque no cartão de qualquer banco na barra superior de Finanças para abrir a página dedicada só daquela conta.",
                "No editor de saldo, use o botão '-' / '+/-' caso uma conta ou carteira esteja negativa.",
                "Defina a Renda Base exclusiva do Plano 60/20/20 (ela orienta suas barras de metas sem inflar o Saldo Real em Contas)."
            ),
            quickTip = "Use a aba 'Transferência' no '+' ou o botão 'Pagar Fatura' no cartão para abater a fatura da conta sem duplicar despesas.",
            keywords = listOf("financas", "banco", "conta", "cartao", "fatura", "credito", "parcela", "negativo", "renda base", "60/20/20", "transferencia"),
            destination = OmniGuideDestination.FINANCES_SUMMARY
        ),
        OmniGuideTopic(
            id = "guide_finances_pix_extract_loans",
            category = OmniGuideCategory.FINANCES,
            emoji = "🧾",
            title = "Leitor de Pix/Boleto/Extrato PDF & Empréstimos",
            summary = "Importe comprovantes, boletos ou extratos bancários com IA e controle empréstimos calculados por parcela.",
            steps = listOf(
                "Na página de um banco ou no botão '+' de Finanças, use o Leitor de Pix/Extrato PDF para extrair lançamentos com IA.",
                "Em 'Metas & Fixas' → 'Empréstimos', escolha 'Parcelado' e informe número de parcelas + valor de cada parcela.",
                "O app calcula o valor total a pagar automaticamente e registra cada amortização vinculada à conta escolhida."
            ),
            quickTip = "Se informar também o valor recebido no empréstimo, o Omni calcula os juros totais e a taxa aproximada.",
            keywords = listOf("pix", "boleto", "extrato", "pdf", "emprestimo", "financiamento", "parcela", "juros", "metas", "fixas"),
            destination = OmniGuideDestination.FINANCES_GOALS
        ),
        OmniGuideTopic(
            id = "guide_finances_investments",
            category = OmniGuideCategory.FINANCES,
            emoji = "📈",
            title = "Carteira de Investimentos, Proventos & Bola de Neve",
            summary = "Acompanhe Ações, FIIs, Renda Fixa e Cripto separados do seu Saldo em Contas, com PM, ROI, DY/YoC e simulador.",
            steps = listOf(
                "Use o card da Conta Corretora para aportes e proventos sem alterar seu 'Saldo Total em Contas' do mês.",
                "Cadastre ativos para acompanhar Preço Médio (PM com taxas), ROI de preço, ROI total e cotações B3 gratuitas.",
                "Na Agenda & Proventos, busque avisos anunciados sob demanda com IA e simule o efeito Bola de Neve."
            ),
            quickTip = "Você pode definir metas percentuais por classe (ex.: 40% FIIs, 40% Ações, 20% Renda Fixa) para balancear seus próximos aportes.",
            keywords = listOf("investimentos", "acoes", "fiis", "renda fixa", "cripto", "corretora", "dividendos", "proventos", "bola de neve", "roi", "dy", "patrimonio"),
            destination = OmniGuideDestination.FINANCES_INVESTMENTS,
            requiredModuleFlag = OmniGuideOptionalFlag.INVESTMENTS
        ),

        // 4) SAÚDE, DOCUMENTOS IA & VACINAS
        OmniGuideTopic(
            id = "guide_health_modules_pdf",
            category = OmniGuideCategory.HEALTH,
            emoji = "🩺",
            title = "Saúde por Pessoa, Trackers & PDF Médico",
            summary = "Cada integrante ativa apenas seus módulos e gera relatórios médicos consolidados prontos para enviar ao médico.",
            steps = listOf(
                "No topo de Saúde, selecione o integrante da família para ver ou registrar dados isolados daquela pessoa.",
                "Crie seus trackers diários em 'Inegociáveis do Dia' (água, vitaminas, caminhada, etc.).",
                "Use 'Gerar / Compartilhar PDF Médico' para enviar o resumo de 7, 30 dias ou histórico completo direto no WhatsApp."
            ),
            quickTip = "As configurações de saúde (Gestação, Glicemia, Pressão, Dia Difícil) são independentes no celular de cada pessoa.",
            keywords = listOf("saude", "pdf", "medico", "whatsapp", "relatorio", "tracker", "inegociaveis", "pessoa"),
            destination = OmniGuideDestination.HEALTH_ROUTINE
        ),
        OmniGuideTopic(
            id = "guide_health_documents_scanner",
            category = OmniGuideCategory.HEALTH,
            emoji = "📄",
            title = "Documentos Médicos IA (Múltiplas Folhas & PDF)",
            summary = "Digitalize pedidos de exames, receitas ou laudos com várias páginas e agende exames na Agenda com 1 toque.",
            steps = listOf(
                "Em Saúde → 'Documentos', toque em '+ Digitalizar / Importar' e anexe várias fotos ou um PDF.",
                "A IA extrai nome do exame, preparo (ex.: jejum), médico e data sugerida automaticamente.",
                "Toque em 'Agendar na Agenda' no pedido extraído para criar o compromisso com alarme e link direto."
            ),
            quickTip = "O resumo salvo em nuvem usa apenas texto e metadados leves — 100% compatível com o plano gratuito sem Firebase Storage.",
            keywords = listOf("documentos", "exame", "receita", "laudo", "scanner", "pdf", "folhas", "paginas", "ia"),
            actionLabel = "Abrir Documentos →",
            destination = OmniGuideDestination.HEALTH_DOCUMENTS
        ),
        OmniGuideTopic(
            id = "guide_health_baby_vaccines",
            category = OmniGuideCategory.HEALTH,
            emoji = "💉",
            title = "Calendário de Vacinas do Bebê & Consultas",
            summary = "Planeja 'O que tomar e Quando tomar' (SUS/PNI e Particulares) com datas calculadas pelo nascimento ou DPP.",
            steps = listOf(
                "Em Saúde → 'Consultas & Vacinas', confira a data de nascimento ou DPP do bebê.",
                "Toque em 'Gerar Calendário com IA' para montar as doses recomendadas do PNI e da rede particular.",
                "Marque doses como 'Tomada', adicione vacinas extras ou toque em 'Agendar na Agenda' para criar alarme."
            ),
            quickTip = "Na mesma aba ficam suas 'Dúvidas e Sintomas para o Médico', onde você marca o que já foi respondido na consulta.",
            keywords = listOf("vacinas", "vacina", "bebe", "calendario", "pni", "sus", "consulta", "duvidas", "pediatra"),
            actionLabel = "Abrir Vacinas →",
            destination = OmniGuideDestination.HEALTH_CONSULTATIONS_VACCINES
        ),
        OmniGuideTopic(
            id = "guide_health_pregnancy",
            category = OmniGuideCategory.HEALTH,
            emoji = "🤰",
            title = "Acompanhamento de Gestação & Evolução do Bebê",
            summary = "Mostra semanas gestacionais, trimestre, tamanho comparativo do bebê e checklist pré-natal sincronizado com o casal.",
            steps = listOf(
                "Informe a DPP (Data Prevista do Parto), o nome e o sexo do bebê no Onboarding ou em Perfil → Módulos.",
                "Alterne o comparador visual entre Doce, Fruta ou Animal e abra o Checklist Pré-Natal no cartão.",
                "Use o atalho '💉 Vacinas do Bebê →' direto do cartão para planejar a caderneta."
            ),
            quickTip = "Mesmo que só um dos pais ative o card no celular, a DPP e o nome do bebê ficam sincronizados na família.",
            keywords = listOf("gestacao", "gravidez", "dpp", "bebe", "prenatal", "semanas", "trimestre"),
            destination = OmniGuideDestination.HEALTH_ROUTINE,
            requiredModuleFlag = OmniGuideOptionalFlag.PREGNANCY
        ),
        OmniGuideTopic(
            id = "guide_health_diabetes",
            category = OmniGuideCategory.HEALTH,
            emoji = "🩸",
            title = "Glicemia, Insulina & Cronômetro Pós-Refeição",
            summary = "Registra medições em 6 períodos, doses de insulina e dispara alarme exato de 1 hora após a refeição.",
            steps = listOf(
                "No Hub ou em Saúde, escolha a refeição no Cronômetro Pós-Refeição de 1h para receber notificação na hora certa.",
                "Toque na notificação para abrir o registro de glicemia já no período correspondente.",
                "Registre doses de insulina rápida/basal e acompanhe tudo no PDF Médico."
            ),
            quickTip = "Você pode personalizar quais períodos de glicemia usa (Jejum, Pós-Café, Pré/Pós-Almoço, Pré/Pós-Janta) em Perfil → Módulos.",
            keywords = listOf("glicemia", "diabetes", "insulina", "cronometro", "refeicao", "jejum"),
            destination = OmniGuideDestination.HEALTH_ROUTINE,
            requiredModuleFlag = OmniGuideOptionalFlag.DIABETES
        ),
        OmniGuideTopic(
            id = "guide_health_bp",
            category = OmniGuideCategory.HEALTH,
            emoji = "❤️",
            title = "Pressão Arterial & Lembrete Diário",
            summary = "Acompanha sistólica, diastólica e pulso com histórico limpo e lembrete fixo configurável.",
            steps = listOf(
                "Registre sua aferição com pressão máxima, mínima e batimentos na aba Saúde.",
                "Configure seu horário diário preferido em Perfil → Módulos de Saúde.",
                "Todas as aferições entram automaticamente no Relatório PDF para levar ao cardiologista ou obstetra."
            ),
            quickTip = "Edite ou exclua qualquer medição tocando nos ícones do histórico diário.",
            keywords = listOf("pressao", "arterial", "batimentos", "pulso", "lembrete"),
            destination = OmniGuideDestination.HEALTH_ROUTINE,
            requiredModuleFlag = OmniGuideOptionalFlag.BLOOD_PRESSURE
        ),
        OmniGuideTopic(
            id = "guide_health_pain_fatigue",
            category = OmniGuideCategory.HEALTH,
            emoji = "🫶",
            title = "Modo Dia Difícil / Dor & Fadiga",
            summary = "Acolhe dias de cansaço ou dor intensa priorizando apenas suas tarefas essenciais na Agenda.",
            steps = listOf(
                "Ative o Modo Dia Difícil no banner da Agenda ou ao registrar sua energia do dia.",
                "As tarefas não essenciais são suavizadas para reduzir sobrecarga mental.",
                "Desative com 1 toque assim que estiver se sentindo melhor."
            ),
            quickTip = "Marque como 'Essencial' apenas o que realmente não pode esperar ao criar suas tarefas.",
            keywords = listOf("dia dificil", "dor", "fadiga", "cansaco", "essencial", "energia"),
            destination = OmniGuideDestination.AGENDA,
            requiredModuleFlag = OmniGuideOptionalFlag.PAIN_FATIGUE
        ),

        // 5) MURAL & LISTA DE COMPRAS INTELIGENTE
        OmniGuideTopic(
            id = "guide_mural_shopping",
            category = OmniGuideCategory.MURAL_SHOPPING,
            emoji = "🛒",
            title = "Lista de Compras por Corredor, Preços & Cupom Fiscal",
            summary = "Separa compras do supermercado por corredor com Memória de Preços, busca gratuita no Google Shopping e leitor de nota fiscal.",
            steps = listOf(
                "Adicione itens na aba 'Lista de Compras' escolhendo corredor e quantidade; os recados ficam isolados na aba 'Recados'.",
                "Toque em 'Estimar Preços' para consultar referências gratuitas na sua cidade ou usar sua Memória de Preços paga.",
                "Ao voltar do mercado, use 'Ler Cupom Fiscal (IA)' para importar os preços pagos, marcar itens e lançar o total em Finanças."
            ),
            quickTip = "Em 'Recados', organize bilhetes da família por prioridade (Urgente, Importante, Normal), fixar no topo ou agendar alarme.",
            keywords = listOf("mural", "compras", "mercado", "corredor", "preco", "cupom", "nota fiscal", "google shopping", "recados", "prioridade"),
            destination = OmniGuideDestination.MURAL_SHOPPING
        ),

        // 6) DIÁRIO PRIVADO
        OmniGuideTopic(
            id = "guide_private_diary",
            category = OmniGuideCategory.DIARY,
            emoji = "📔",
            title = "Diário Privado com PIN/Biometria & Carta de Apoio IA",
            summary = "Seu espaço 100% individual (nunca vai para a família) com humor por hora, sintomas e Carta de Apoio gerada pela IA.",
            steps = listOf(
                "Toque em '🔓 Biometria' no topo do Diário para ativar bloqueio por impressão digital e PIN de reserva.",
                "Registre seu humor do turno, sintomas rápidos e pensamentos do dia sem compartilhar com ninguém.",
                "Peça sua 'Carta de Apoio IA' personalizada com base no que você escreveu nos últimos dias."
            ),
            quickTip = "Enquanto o bloqueio estiver ativo, você pode trancar manualmente a qualquer momento no botão '🔒 Trancar'.",
            keywords = listOf("diario", "privado", "pin", "biometria", "carta", "apoio", "humor", "sintomas", "ia"),
            destination = OmniGuideDestination.DIARY
        ),

        // 7) PERSONALIZAÇÃO, WIDGETS & BACKUP
        OmniGuideTopic(
            id = "guide_colors_widgets_backup",
            category = OmniGuideCategory.SYSTEM,
            emoji = "🎨",
            title = "Estúdio de Cores, 4 Widgets, Backup JSON & Atualizações",
            summary = "Personalize temas Claro/Escuro/AMOLED independentes, use os 4 widgets na tela inicial e proteja tudo com backup JSON.",
            steps = listOf(
                "Em Perfil → 1. Estúdio de Cores, personalize fundo, cartões, fonte e cor de cada aba separadamente para Claro, Escuro e AMOLED.",
                "Adicione até 4 widgets do Omni na tela inicial do Android (Resumo Completo, Lista de Compras, Saldo & Finanças e Glicemia/Saúde).",
                "Em Perfil → 7. Backup (.json), exporte ou restaure um arquivo único offline e acompanhe atualizações diretas no topo do Perfil."
            ),
            quickTip = "Cada membro da família mantém seu próprio Estúdio de Cores e tema salvo sem interferir no celular do outro.",
            keywords = listOf("cores", "estudio", "tema", "amoled", "widget", "widgets", "backup", "json", "atualizacao", "ota", "personalizacao"),
            actionLabel = "Abrir Estúdio de Cores →",
            destination = OmniGuideDestination.PROFILE_COLOR_STUDIO
        )
    )

    fun filterTopics(
        query: String,
        selectedCategory: OmniGuideCategory,
        config: AppCustomizationConfig,
        showAllModules: Boolean
    ): Pair<List<OmniGuideTopic>, Int> {
        val all = allTopics + featuredAiGuideTopic
        val hiddenByProfile = all.count { topic ->
            !showAllModules && isTopicHiddenByProfile(topic, config)
        }
        val normalizedQuery = query.trim().lowercase()

        val visible = all.filter { topic ->
            val categoryMatch = selectedCategory == OmniGuideCategory.ALL || topic.category == selectedCategory
            val moduleVisible = showAllModules || normalizedQuery.isNotBlank() || !isTopicHiddenByProfile(topic, config)
            val queryMatch = if (normalizedQuery.isBlank()) {
                true
            } else {
                topic.title.lowercase().contains(normalizedQuery) ||
                    topic.summary.lowercase().contains(normalizedQuery) ||
                    topic.quickTip.lowercase().contains(normalizedQuery) ||
                    topic.category.label.lowercase().contains(normalizedQuery) ||
                    topic.steps.any { it.lowercase().contains(normalizedQuery) } ||
                    topic.keywords.any { it.lowercase().contains(normalizedQuery) }
            }
            categoryMatch && moduleVisible && queryMatch
        }
        return visible to hiddenByProfile
    }

    private fun isTopicHiddenByProfile(
        topic: OmniGuideTopic,
        config: AppCustomizationConfig
    ): Boolean {
        return when (topic.requiredModuleFlag) {
            OmniGuideOptionalFlag.PREGNANCY -> !config.pregnancyEnabled
            OmniGuideOptionalFlag.DIABETES -> !config.diabetesEnabled
            OmniGuideOptionalFlag.BLOOD_PRESSURE -> !config.bloodPressureEnabled
            OmniGuideOptionalFlag.PAIN_FATIGUE -> !config.chronicPainFatigueEnabled
            OmniGuideOptionalFlag.INVESTMENTS -> !config.investmentsEnabled
            else -> false
        }
    }
}
