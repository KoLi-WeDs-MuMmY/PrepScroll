package com.example.data

object OfficialSyllabusCatalog {

    val allUnits: List<SyllabusUnit> = listOf(
        // PHYSICS (20 Official NTA JEE Main / NMC NEET UG Units)
        SyllabusUnit("phy_01", Subject.PHYSICS, ExamTag.BOTH, 1, "Physics & Measurement", listOf("SI units", "Dimensional analysis", "Significant figures", "Error propagation", "Vernier & screw gauge")),
        SyllabusUnit("phy_02", Subject.PHYSICS, ExamTag.BOTH, 2, "Kinematics", listOf("Motion in 1D", "Velocity-time graphs", "Projectile motion", "Relative velocity", "Uniform circular motion")),
        SyllabusUnit("phy_03", Subject.PHYSICS, ExamTag.BOTH, 3, "Laws of Motion", listOf("Newton's laws", "Impulse & momentum", "Static & kinetic friction", "Banking of roads", "Circular dynamics")),
        SyllabusUnit("phy_04", Subject.PHYSICS, ExamTag.BOTH, 4, "Work, Energy & Power", listOf("Work-energy theorem", "Conservative forces", "Potential energy curves", "Vertical circle", "Elastic & inelastic collisions")),
        SyllabusUnit("phy_05", Subject.PHYSICS, ExamTag.BOTH, 5, "Rotational Motion", listOf("Centre of mass", "Torque & angular momentum", "Moment of inertia", "Parallel & perpendicular axes", "Rolling motion")),
        SyllabusUnit("phy_06", Subject.PHYSICS, ExamTag.BOTH, 6, "Gravitation", listOf("Universal gravitation", "Variation of g", "Kepler's laws", "Escape velocity", "Orbital satellites")),
        SyllabusUnit("phy_07", Subject.PHYSICS, ExamTag.BOTH, 7, "Properties of Solids & Liquids", listOf("Young's modulus", "Pascal & Bernoulli", "Viscosity & Stokes' law", "Surface tension & capillarity", "Calorimetry & heat transfer")),
        SyllabusUnit("phy_08", Subject.PHYSICS, ExamTag.BOTH, 8, "Thermodynamics", listOf("Zeroth & First Law", "Isothermal & adiabatic processes", "PV work & graphs", "Second Law", "Reversible processes")),
        SyllabusUnit("phy_09", Subject.PHYSICS, ExamTag.BOTH, 9, "Kinetic Theory of Gases", listOf("Ideal gas law", "RMS & average speed", "Degrees of freedom", "Equipartition of energy", "Mean free path")),
        SyllabusUnit("phy_10", Subject.PHYSICS, ExamTag.BOTH, 10, "Oscillations & Waves", listOf("SHM equations & energy", "Simple pendulum", "Wave speed & superposition", "Standing waves & organ pipes", "Beats")),
        SyllabusUnit("phy_11", Subject.PHYSICS, ExamTag.BOTH, 11, "Electrostatics", listOf("Coulomb's law", "Electric field & dipole", "Gauss's law", "Electric potential", "Capacitors & dielectrics")),
        SyllabusUnit("phy_12", Subject.PHYSICS, ExamTag.BOTH, 12, "Current Electricity", listOf("Drift velocity & Ohm's law", "Kirchhoff's laws", "Wheatstone & meter bridge", "Internal resistance & cells", "Electrical power")),
        SyllabusUnit("phy_13", Subject.PHYSICS, ExamTag.BOTH, 13, "Magnetic Effects & Magnetism", listOf("Biot-Savart law", "Ampere's circuital law", "Lorentz force", "Moving coil galvanometer", "Dia, para & ferromagnetism")),
        SyllabusUnit("phy_14", Subject.PHYSICS, ExamTag.BOTH, 14, "EM Induction & AC", listOf("Faraday & Lenz law", "Motional EMF", "Self & mutual inductance", "LCR series resonance", "Transformer & power factor")),
        SyllabusUnit("phy_15", Subject.PHYSICS, ExamTag.BOTH, 15, "Electromagnetic Waves", listOf("Displacement current", "Transverse EM wave properties", "EM spectrum bands", "Energy density & Poynting", "Applications")),
        SyllabusUnit("phy_16", Subject.PHYSICS, ExamTag.BOTH, 16, "Optics", listOf("Mirror & lens formulas", "Total internal reflection", "Prism deviation", "Young's double slit", "Diffraction & polarisation")),
        SyllabusUnit("phy_17", Subject.PHYSICS, ExamTag.BOTH, 17, "Dual Nature of Matter & Radiation", listOf("Photoelectric effect", "Einstein's equation", "Work function & graphs", "de Broglie wavelength", "Photon momentum")),
        SyllabusUnit("phy_18", Subject.PHYSICS, ExamTag.BOTH, 18, "Atoms & Nuclei", listOf("Bohr hydrogen model", "Energy levels & spectra", "Mass defect & binding energy", "Nuclear fission & fusion", "Nuclear size & density")),
        SyllabusUnit("phy_19", Subject.PHYSICS, ExamTag.BOTH, 19, "Electronic Devices", listOf("p-n junction diode", "Rectifiers", "Zener voltage regulator", "LED & photodiode", "Logic gates")),
        SyllabusUnit("phy_20", Subject.PHYSICS, ExamTag.BOTH, 20, "Experimental Skills", listOf("Vernier calipers", "Screw gauge", "Simple pendulum plot", "Ohm's law circuit", "Focal length & prism")),

        // CHEMISTRY (20 Official NTA JEE Main / NMC NEET UG Units)
        SyllabusUnit("chem_01", Subject.CHEMISTRY, ExamTag.BOTH, 1, "Some Basic Concepts in Chemistry", listOf("Mole concept", "Stoichiometry", "Limiting reagent", "Empirical & molecular formula", "Molarity & molality")),
        SyllabusUnit("chem_02", Subject.CHEMISTRY, ExamTag.BOTH, 2, "Atomic Structure", listOf("Bohr atom & spectra", "de Broglie & Heisenberg", "Quantum numbers", "Aufbau, Pauli & Hund", "Orbital nodes")),
        SyllabusUnit("chem_03", Subject.CHEMISTRY, ExamTag.BOTH, 3, "Chemical Bonding & Structure", listOf("VSEPR geometry", "Hybridisation", "Molecular Orbital Theory", "Dipole moment & Fajan's rule", "Hydrogen bonding")),
        SyllabusUnit("chem_04", Subject.CHEMISTRY, ExamTag.BOTH, 4, "Chemical Thermodynamics", listOf("Enthalpy & Hess's law", "Bond enthalpy", "Entropy & spontaneity", "Gibbs free energy", "Internal energy & work")),
        SyllabusUnit("chem_05", Subject.CHEMISTRY, ExamTag.BOTH, 5, "Solutions", listOf("Raoult's law", "Ideal & non-ideal solutions", "Colligative properties", "Van 't Hoff factor", "Henry's law")),
        SyllabusUnit("chem_06", Subject.CHEMISTRY, ExamTag.BOTH, 6, "Equilibrium", listOf("Kp & Kc relation", "Le Chatelier's principle", "Acid-base pH", "Buffer solutions", "Solubility product Ksp")),
        SyllabusUnit("chem_07", Subject.CHEMISTRY, ExamTag.BOTH, 7, "Redox & Electrochemistry", listOf("Oxidation number", "Nernst equation", "Kohlrausch's law", "Faraday's electrolysis", "Fuel cells & corrosion")),
        SyllabusUnit("chem_08", Subject.CHEMISTRY, ExamTag.BOTH, 8, "Chemical Kinetics", listOf("Rate law & order", "Zero & first order half-life", "Arrhenius equation", "Activation energy", "Collision theory")),
        SyllabusUnit("chem_09", Subject.CHEMISTRY, ExamTag.BOTH, 9, "Classification & Periodicity", listOf("Modern periodic trends", "Atomic & ionic radii", "Ionisation enthalpy", "Electron gain enthalpy", "Electronegativity")),
        SyllabusUnit("chem_10", Subject.CHEMISTRY, ExamTag.BOTH, 10, "p-Block Elements", listOf("Group 13 & 14 trends", "Group 15 hydrides & oxides", "Group 16 oxoacids", "Group 17 halogens", "Group 18 noble gases")),
        SyllabusUnit("chem_11", Subject.CHEMISTRY, ExamTag.BOTH, 11, "d- and f-Block Elements", listOf("Variable oxidation states", "Magnetic moment", "KMnO4 & K2Cr2O7", "Lanthanoid contraction", "Catalytic properties")),
        SyllabusUnit("chem_12", Subject.CHEMISTRY, ExamTag.BOTH, 12, "Coordination Compounds", listOf("Werner's theory", "IUPAC nomenclature", "Isomerism", "Valence Bond Theory", "Crystal Field Theory")),
        SyllabusUnit("chem_13", Subject.CHEMISTRY, ExamTag.BOTH, 13, "Purification & Characterisation", listOf("Distillation & chromatography", "Lassaigne's test", "Dumas & Kjeldahl", "Carius estimation", "Empirical formula")),
        SyllabusUnit("chem_14", Subject.CHEMISTRY, ExamTag.BOTH, 14, "Basic Principles of Organic", listOf("IUPAC naming", "Inductive & resonance", "Hyperconjugation", "Carbocation & carbanion stability", "Stereoisomerism")),
        SyllabusUnit("chem_15", Subject.CHEMISTRY, ExamTag.BOTH, 15, "Hydrocarbons", listOf("Alkanes conformation", "Markovnikov & anti-Markovnikov", "Ozonolysis", "Alkynes acidity", "Benzene EAS directing effects")),
        SyllabusUnit("chem_16", Subject.CHEMISTRY, ExamTag.BOTH, 16, "Organic Compounds with Halogens", listOf("SN1 vs SN2 mechanisms", "E1 vs E2 elimination", "Chiral stereochemistry", "Aryl halide stability", "Grignard reactions")),
        SyllabusUnit("chem_17", Subject.CHEMISTRY, ExamTag.BOTH, 17, "Organic Compounds with Oxygen", listOf("Alcohol dehydration & oxidation", "Phenol Reimer-Tiemann & Kolbe", "Aldol & Cannizzaro", "Nucleophilic addition", "Carboxylic acid acidity")),
        SyllabusUnit("chem_18", Subject.CHEMISTRY, ExamTag.BOTH, 18, "Organic Compounds with Nitrogen", listOf("Amine basicity order", "Gabriel phthalimide", "Hofmann bromamide", "Carbylamine test", "Diazonium coupling")),
        SyllabusUnit("chem_19", Subject.CHEMISTRY, ExamTag.BOTH, 19, "Biomolecules", listOf("Glucose cyclic structure", "Disaccharides & polysaccharides", "Amino acids & zwitterion", "Protein structure & enzymes", "DNA/RNA & vitamins")),
        SyllabusUnit("chem_20", Subject.CHEMISTRY, ExamTag.BOTH, 20, "Practical Chemistry", listOf("Cation & anion salt analysis", "Functional group tests", "Titration indicators", "Colloid & enthalpy labs", "Inorganic preparations")),

        // MATHEMATICS (14 Official NTA JEE Main Units)
        SyllabusUnit("math_01", Subject.MATHS, ExamTag.JEE, 1, "Sets, Relations & Functions", listOf("Equivalence relations", "One-one & onto functions", "Domain & range", "Composition & inverse", "Binary operations")),
        SyllabusUnit("math_02", Subject.MATHS, ExamTag.JEE, 2, "Complex Numbers & Quadratics", listOf("Argand plane & modulus", "Argument & Euler form", "Cube roots of unity", "Discriminant & roots", "Location of roots")),
        SyllabusUnit("math_03", Subject.MATHS, ExamTag.JEE, 3, "Matrices & Determinants", listOf("Matrix multiplication", "Adjoint & inverse", "Properties of determinants", "Cramer's rule", "System of linear equations")),
        SyllabusUnit("math_04", Subject.MATHS, ExamTag.JEE, 4, "Permutations & Combinations", listOf("Fundamental counting principle", "Circular permutations", "Restricted arrangements", "Identical object distribution", "Derangements")),
        SyllabusUnit("math_05", Subject.MATHS, ExamTag.JEE, 5, "Binomial Theorem", listOf("General & middle term", "Greatest term", "Binomial coefficient sums", "Divisibility & remainders", "Multinomial basics")),
        SyllabusUnit("math_06", Subject.MATHS, ExamTag.JEE, 6, "Sequence & Series", listOf("AP & GP sums", "AGP summation", "AM >= GM >= HM", "Telescoping series", "Special sum formulas")),
        SyllabusUnit("math_07", Subject.MATHS, ExamTag.JEE, 7, "Limit, Continuity & Diff.", listOf("Standard limits & L'Hopital", "1^infinity form", "Continuity & differentiability", "Maxima & minima", "Monotonicity & tangents")),
        SyllabusUnit("math_08", Subject.MATHS, ExamTag.JEE, 8, "Integral Calculus", listOf("Substitution & by parts", "Partial fractions", "King's property", "Newton-Leibniz rule", "Area under curves")),
        SyllabusUnit("math_09", Subject.MATHS, ExamTag.JEE, 9, "Differential Equations", listOf("Order & degree", "Variable separable", "Homogeneous ODE", "Linear integrating factor", "Exact & Bernoulli forms")),
        SyllabusUnit("math_10", Subject.MATHS, ExamTag.JEE, 10, "Coordinate Geometry", listOf("Straight lines & family", "Circle tangents & chords", "Parabola focal properties", "Ellipse eccentricity", "Hyperbola asymptotes")),
        SyllabusUnit("math_11", Subject.MATHS, ExamTag.JEE, 11, "Three-Dimensional Geometry", listOf("Direction cosines & ratios", "Line equations", "Shortest distance between skew lines", "Coplanarity", "Angle between lines")),
        SyllabusUnit("math_12", Subject.MATHS, ExamTag.JEE, 12, "Vector Algebra", listOf("Dot & cross products", "Scalar triple product", "Vector triple product", "Projection & components", "Geometry applications")),
        SyllabusUnit("math_13", Subject.MATHS, ExamTag.JEE, 13, "Statistics & Probability", listOf("Mean, variance & SD", "Conditional probability", "Bayes' theorem", "Random variables", "Binomial distribution")),
        SyllabusUnit("math_14", Subject.MATHS, ExamTag.JEE, 14, "Trigonometry", listOf("Compound & multiple angles", "Transformation identities", "Trigonometric equations", "Inverse trig properties", "Principal value ranges")),

        // BIOLOGY (10 Official NMC NEET UG Units / All 32 NCERT Chapters)
        SyllabusUnit("bio_01", Subject.BIOLOGY, ExamTag.NEET, 1, "Diversity in Living World", listOf("The Living World", "Biological Classification", "Plant Kingdom", "Animal Kingdom")),
        SyllabusUnit("bio_02", Subject.BIOLOGY, ExamTag.NEET, 2, "Structural Organisation", listOf("Morphology of Flowering Plants", "Anatomy of Flowering Plants", "Structural Organisation in Animals (incl. Frog)")),
        SyllabusUnit("bio_03", Subject.BIOLOGY, ExamTag.NEET, 3, "Cell Structure & Function", listOf("Cell: The Unit of Life", "Biomolecules", "Cell Cycle & Cell Division")),
        SyllabusUnit("bio_04", Subject.BIOLOGY, ExamTag.NEET, 4, "Plant Physiology", listOf("Photosynthesis in Higher Plants", "Respiration in Plants", "Plant Growth & Development")),
        SyllabusUnit("bio_05", Subject.BIOLOGY, ExamTag.NEET, 5, "Human Physiology", listOf("Breathing & Exchange of Gases", "Body Fluids & Circulation", "Excretory Products & Elimination", "Locomotion & Movement", "Neural Control & Coordination", "Chemical Coordination & Integration")),
        SyllabusUnit("bio_06", Subject.BIOLOGY, ExamTag.NEET, 6, "Reproduction", listOf("Sexual Reproduction in Flowering Plants", "Human Reproduction", "Reproductive Health")),
        SyllabusUnit("bio_07", Subject.BIOLOGY, ExamTag.NEET, 7, "Genetics & Evolution", listOf("Principles of Inheritance & Variation", "Molecular Basis of Inheritance", "Evolution")),
        SyllabusUnit("bio_08", Subject.BIOLOGY, ExamTag.NEET, 8, "Biology & Human Welfare", listOf("Human Health & Disease", "Microbes in Human Welfare")),
        SyllabusUnit("bio_09", Subject.BIOLOGY, ExamTag.NEET, 9, "Biotechnology & Applications", listOf("Biotechnology: Principles & Processes", "Biotechnology & Its Applications")),
        SyllabusUnit("bio_10", Subject.BIOLOGY, ExamTag.NEET, 10, "Ecology & Environment", listOf("Organisms & Populations", "Ecosystem", "Biodiversity & Conservation")),
    )

    private val byId: Map<String, SyllabusUnit> = allUnits.associateBy { it.id }

    fun unitById(id: String?): SyllabusUnit? = id?.let { byId[it] }

    fun unitsForSubject(subject: Subject): List<SyllabusUnit> =
        allUnits.filter { it.subject == subject }

    fun matchUnitForConcept(
        subject: Subject,
        title: String,
        subtitle: String = "",
        seriesName: String = "",
        explicitUnitId: String? = null,
    ): SyllabusUnit {
        explicitUnitId?.let { byId[it]?.let { found -> return found } }
        val candidates = unitsForSubject(subject)
        val haystack = "$title $subtitle $seriesName".lowercase()
        val tokens = haystack
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }
            .toSet()

        var bestUnit = candidates.first()
        var bestScore = -1
        candidates.forEach { unit ->
            var score = 0
            val titleLower = unit.title.lowercase()
            if (haystack.contains(titleLower)) score += 12
            val titleWords = titleLower.replace(Regex("[^a-z0-9 ]"), " ").split(Regex("\\s+")).filter { it.length >= 4 }
            score += titleWords.count { it in tokens } * 3
            unit.subtopics.forEach { sub ->
                val subLower = sub.lowercase()
                if (haystack.contains(subLower)) score += 8
                val subWords = subLower.replace(Regex("[^a-z0-9 ]"), " ").split(Regex("\\s+")).filter { it.length >= 4 }
                score += subWords.count { it in tokens } * 2
            }
            if (score > bestScore) {
                bestScore = score
                bestUnit = unit
            }
        }
        return bestUnit
    }

    fun compactSyllabusPromptBlock(subject: Subject? = null): String {
        val list = if (subject != null) unitsForSubject(subject) else allUnits
        return list.groupBy { it.subject }.entries.joinToString("\n") { (subj, units) ->
            val names = units.joinToString("; ") { "${it.id}:${it.title}" }
            "${subj.name}: $names"
        }
    }
}
