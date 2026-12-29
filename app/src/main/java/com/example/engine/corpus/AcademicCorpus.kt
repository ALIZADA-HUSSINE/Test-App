package com.example.engine.corpus

data class CorpusDocument(
    val title: String,
    val subject: String,
    val author: String,
    val rawText: String,
)

/**
 * Built-in academic test dataset (English + Persian/Dari) strictly for offline
 * testing, verification, and immediate exploration when requested by the user.
 */
object AcademicCorpus {

    val biologySample = CorpusDocument(
        title = "Cell Biology & Molecular Genetics",
        subject = "Biology",
        author = "ExamForge Reference Corpus",
        rawText = """
Chapter 1: Cellular Bioenergetics & Organelles
--- Page 1 ---
Mitochondria: A double-membrane organelle that produces cellular ATP through oxidative phosphorylation and drives aerobic respiration.
ATP Synthase: A rotary transmembrane enzyme complex that synthesizes ATP using the electrochemical proton gradient across the inner mitochondrial membrane.
Glycolysis: The metabolic pathway that breaks down glucose into two pyruvate molecules inside the cytosol without requiring oxygen.
Fermentation: An anaerobic process that regenerates NAD+ so glycolysis can continue when oxygen is unavailable. However, fermentation yields far less ATP than oxidative phosphorylation.
Activity: Color the diagram of a plant cell with green pencils and share with a partner.
--- Page 2 ---
Chloroplast: The photosynthetic organelle in plants and algae containing thylakoid membranes where light energy drives carbon fixation.
Photosynthesis: The conversion of light energy, water, and carbon dioxide into glucose and oxygen according to the equation 6CO2 + 6H2O -> C6H12O6 + 6O2.
Osmosis: The passive diffusion of water across a selectively permeable membrane from a region of lower solute concentration to higher solute concentration.
Hypertonic Solution: A surrounding medium with higher solute concentration that causes water to leave the cell and leads to plasmolysis in plants.
Exercise: Discuss your favorite fruit with your classmate.

Chapter 2: DNA Replication & Gene Expression
--- Page 3 ---
DNA Helicase: The enzyme that unwinds the double-stranded DNA helix by breaking hydrogen bonds between complementary nitrogenous base pairs at the replication fork.
DNA Polymerase: The catalytic enzyme that synthesizes a new DNA strand strictly in the 5' to 3' direction by adding complementary deoxyribonucleotides.
Okazaki Fragments: Short discontinuous DNA segments synthesized on the lagging strand during replication because DNA Polymerase cannot add nucleotides in the 3' to 5' direction.
DNA Ligase: The enzyme that covalently seals sugar-phosphate nicks between adjacent Okazaki fragments on the lagging strand.
--- Page 4 ---
Transcription: The synthesis of complementary messenger RNA from a DNA template catalyzed by RNA Polymerase inside the nucleus.
Translation: The ribosomal process that decodes mRNA codons into a specific sequence of amino acids to build a functional polypeptide.
Mutation: A permanent alteration in the nucleotide sequence of DNA that can lead to modified protein structure or loss of enzymatic function.
Epigenetics: Heritable changes in gene expression caused by DNA methylation or histone modification without altering the underlying nucleotide sequence.
        """.trimIndent(),
    )

    val physicsSample = CorpusDocument(
        title = "Thermodynamics & Classical Mechanics",
        subject = "Physics",
        author = "ExamForge Reference Corpus",
        rawText = """
Chapter 1: Laws of Motion & Energy Conservation
--- Page 1 ---
Newton Second Law: The acceleration of a body is directly proportional to the net force acting on it and inversely proportional to its mass, expressed as F = m * a.
Momentum: The product of an object's mass and velocity, defined as p = m * v, which remains conserved in an isolated system with zero net external force.
Impulse: The integral of force over the time interval of action that causes an equivalent change in linear momentum.
Kinetic Energy: The energy possessed by a moving mass equal to K = 0.5 * m * v^2, scaling quadratically with speed rather than linearly.
Warm-up: Draw a bicycle moving down a hill in your notebook.
--- Page 2 ---
Work-Energy Theorem: The principle stating that the net work performed on a particle equals the exact change in its kinetic energy.
Elastic Collision: A collision in which both total linear momentum and total kinetic energy remain conserved throughout the interaction.
Inelastic Collision: A collision in which linear momentum is conserved, however kinetic energy is partially transformed into thermal energy or permanent deformation.

Chapter 2: Entropy & Thermodynamic Cycles
--- Page 3 ---
First Law of Thermodynamics: The conservation of energy principle stating that the change in internal energy equals heat added minus work done by the system, written as ΔU = Q - W.
Second Law of Thermodynamics: The law that total entropy of an isolated system never decreases spontaneously and approaches a maximum at thermal equilibrium.
Entropy: A state function quantifying the microscopic disorder or number of accessible microstates within a thermodynamic system.
Carnot Efficiency: The theoretical maximum efficiency of any heat engine operating between hot and cold reservoirs, given by η = 1 - (Tc / Th).
--- Page 4 ---
Adiabatic Process: A thermodynamic transformation occurring with zero heat exchange (Q = 0) between the system and its surroundings.
Isothermal Process: A process executed at constant temperature where ΔU = 0 for an ideal gas, causing all absorbed heat to convert directly into work.
Homework: Write three sentences about how you stay cool in summer.
        """.trimIndent(),
    )

    val dariChemistrySample = CorpusDocument(
        title = "مبانی کیمیا و ساختار اتم",
        subject = "Chemistry (Dari / Persian)",
        author = "مجموعه آزمون‌ساز اکزم‌فورج",
        rawText = """
فصل 1: ساختار اتم و ذرات بنیادی
صفحه 1
اتم: کوچک‌ترین واحد سازنده یک عنصر کیمیایی است که خواص کیمیایی آن عنصر را حفظ می‌کند و از هسته و الکترون تشکیل شده است.
پروتون: ذره دارای چارج مثبت در هسته اتم است که عدد اتمی عنصر را به‌صورت دقیق تعیین می‌کند و در تمام ایزوتوپ‌های یک عنصر ثابت است.
نوترون: ذره بدون چارج در هسته اتم است که همراه با پروتون عدد کتلی اتم را تشکیل می‌دهد.
ایزوتوپ: اتم‌های مربوط به یک عنصر واحد که تعداد پروتون یکسان دارند اما به دلیل تفاوت در تعداد نوترون‌ها، کتله اتمی متفاوتی نشان می‌دهند.
فعالیت: شکل یک اتم را در کتابچه خود رسم کرده و با رنگ‌های مختلف تزیین کنید.
صفحه 2
الکترون: ذره با چارج منفی و کتله بسیار ناچیز است که در اوربیتال‌های اطراف هسته حرکت می‌کند و در تشکیل پیوند کیمیایی نقش اصلی دارد.
انرژی یونیزیشن: حداقل انرژی لازم برای جدا کردن یک الکترون از قشر خارجی یک اتم خنثی در حالت گازی است.
الکترونگاتیویتی: توانایی نسبی یک اتم برای جذب الکترون‌های پیوندی به‌سوی خود در یک مالیکول است که با کاهش شعاع اتمی افزایش می‌یابد.

فصل 2: پیوندهای کیمیایی و واکنش‌ها
صفحه 3
پیوند آیونی: پیوندی است که در اثر انتقال کامل الکترون از یک فلز به یک غیرفلز تشکیل شده و باعث ایجاد جاذبه الکترواستاتیک بین آیون‌های مخالف می‌شود.
پیوند کووالانتی: پیوندی است که از اشتراک الکترون‌ها میان دو اتم غیرفلزی پدید می‌آید و سبب تشکیل مالیکول‌های پایدار می‌گردد.
قانون بقای کتله: قانونی است که بیان می‌کند در یک واکنش کیمیایی بسته، مجموع کتله مواد اولیه با مجموع کتله محصولات دقیقاً برابر است.
اکسیدیشن: فرایندی است که در آن یک ذره یا اتم الکترون از دست می‌دهد و منجر به افزایش عدد اکسیدیشن آن می‌شود.
ریدکشن: فرایندی است که در آن یک ذره الکترون می‌گیرد و باعث کاهش عدد اکسیدیشن آن می‌گردد.
تمرین: نام پنج فلز موجود در خانه را بنویسید.
        """.trimIndent(),
    )

    val allSamples: List<CorpusDocument> = listOf(biologySample, physicsSample, dariChemistrySample)
}
