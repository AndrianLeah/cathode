import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Handle
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import java.io.File
import java.util.zip.ZipFile

/**
 * A reference that the resolved classpath cannot satisfy: [caller] (`Class.method`, or the class itself for its
 * superclass and interfaces), in [jar], names [missing]: `class a.B`, `method int a.B.size(java.lang.String)` or
 * `field long a.B.LIMIT`.
 */
data class LinkageProblem(val jar: String, val caller: String, val missing: String) {
    /** How the report lists it, and how the allow-list names it. */
    val entry get() = "$caller -> $missing"
}

/**
 * Finds the classes, methods and fields that code on a classpath names and the classpath lacks: a library compiled
 * against another version of a library than the one resolved. Each is a NoClassDefFoundError, NoSuchMethodError or
 * NoSuchFieldError, but only once that code runs, so neither R8 nor a smoke run sees one in code they do not reach;
 * this reads every class.
 *
 * It judges every class, method and field a class names in its code (instructions, method handles, caught exceptions)
 * and as its superclass and interfaces. A member is there when its class or a supertype declares it with that
 * descriptor. It does not judge:
 * - the framework: the classes and packages of the platform (android.jar), and their members (minSdk is Lint's job);
 * - optional dependencies: classes in packages the classpath has nothing in, such as a library's support for a library
 *   the app does not ship, which R8's rules already `-dontwarn`;
 * - resource classes (`R`, `R$…`), which the app's build generates;
 * - a member of a class whose supertypes reach a class neither has.
 */
object Linkage {
    fun problems(classpath: List<File>, platform: List<File>): List<LinkageProblem> {
        val index = ClassIndex(classpath, platform)
        val problems = sortedSetOf(compareBy(LinkageProblem::jar, LinkageProblem::caller, LinkageProblem::missing))
        classpath.forEach { jar ->
            jar.forEachClass { reader ->
                reader.accept(References { caller, owner, member ->
                    index.missing(owner, member)?.let { problems += LinkageProblem(jar.name, caller, it) }
                }, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
            }
        }
        return problems.toList()
    }
}

/** A field or method as a reference names it, and as a class declares it. */
private data class Member(val name: String, val descriptor: String) {
    fun describe(owner: String): String {
        val where = "${owner.dotted}.$name"
        if (!descriptor.startsWith("(")) return "field ${Type.getType(descriptor).className} $where"
        val method = Type.getMethodType(descriptor)
        val parameters = method.argumentTypes.joinToString(", ") { it.className }
        return "method ${method.returnType.className} $where($parameters)"
    }
}

/** What linking needs of a class: its supertypes and the members it declares. */
private class Shape(val supertypes: List<String>, val members: Set<Member>)

/** The classes of the classpath and of the platform, by internal name (`a/b/C`). */
private class ClassIndex(classpath: List<File>, platform: List<File>) {
    private val classes = shapes(classpath)
    private val framework = shapes(platform)
    private val packages = classes.keys.mapTo(HashSet()) { it.packageName }
    private val frameworkPackages = framework.keys.mapTo(HashSet()) { it.packageName }

    /** What [owner] (an internal name or an array descriptor) lacks of [member], or of itself for a null [member]. */
    fun missing(owner: String, member: Member?): String? {
        val name = owner.elementClass ?: return null
        if (name.isResourceClass || name.packageName in frameworkPackages) return null
        if (name !in classes) return if (name.packageName in packages) "class ${name.dotted}" else null
        if (member == null || owner.startsWith("[") || declares(name, member) != false) return null
        return member.describe(name)
    }

    /** Whether [owner] or a supertype declares [member]; null when a supertype is in neither index. */
    private fun declares(owner: String, member: Member): Boolean? {
        val queue = ArrayDeque(listOf(owner))
        val seen = HashSet<String>()
        var complete = true
        while (queue.isNotEmpty()) {
            val name = queue.removeFirst()
            if (!seen.add(name)) continue
            val shape = framework[name] ?: classes[name]
            if (shape == null) complete = false
            else if (member in shape.members) return true
            else queue += shape.supertypes
        }
        return if (complete) false else null
    }

    private fun shapes(jars: List<File>): Map<String, Shape> = buildMap {
        jars.forEach { jar ->
            jar.forEachClass { reader ->
                if (reader.className in this) return@forEachClass
                val members = HashSet<Member>()
                reader.accept(object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitField(
                        access: Int, name: String, descriptor: String, signature: String?, value: Any?,
                    ): FieldVisitor? {
                        members += Member(name, descriptor)
                        return null
                    }

                    override fun visitMethod(
                        access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<String>?,
                    ): MethodVisitor? {
                        members += Member(name, descriptor)
                        return null
                    }
                }, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
                put(reader.className, Shape(listOfNotNull(reader.superName) + reader.interfaces, members))
            }
        }
    }
}

/** Calls [onReference] with each class (a null member) and member a class names, and the caller that names it. */
private class References(
    private val onReference: (caller: String, owner: String, member: Member?) -> Unit,
) : ClassVisitor(Opcodes.ASM9) {
    private lateinit var className: String

    override fun visit(
        version: Int, access: Int, name: String, signature: String?, superName: String?, interfaces: Array<String>?,
    ) {
        className = name
        (listOfNotNull(superName) + interfaces.orEmpty()).forEach { onReference(name.dotted, it, null) }
    }

    override fun visitMethod(
        access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<String>?,
    ): MethodVisitor = Code("${className.dotted}.$name")

    private inner class Code(private val caller: String) : MethodVisitor(Opcodes.ASM9) {
        private fun usesClass(name: String) = onReference(caller, name, null)

        private fun usesMember(owner: String, name: String, descriptor: String) =
            onReference(caller, owner, Member(name, descriptor))

        private fun usesConstant(value: Any?) {
            when (value) {
                is Type -> if (value.sort != Type.METHOD) usesClass(value.internalName)
                is Handle -> usesMember(value.owner, value.name, value.desc)
            }
        }

        override fun visitTypeInsn(opcode: Int, type: String) = usesClass(type)

        override fun visitMultiANewArrayInsn(descriptor: String, numDimensions: Int) = usesClass(descriptor)

        override fun visitTryCatchBlock(start: Label?, end: Label?, handler: Label?, type: String?) {
            type?.let(::usesClass)
        }

        override fun visitFieldInsn(opcode: Int, owner: String, name: String, descriptor: String) =
            usesMember(owner, name, descriptor)

        override fun visitMethodInsn(
            opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean,
        ) = usesMember(owner, name, descriptor)

        override fun visitInvokeDynamicInsn(name: String, descriptor: String, bootstrap: Handle, vararg args: Any?) {
            usesConstant(bootstrap)
            args.forEach(::usesConstant)
        }

        override fun visitLdcInsn(value: Any?) = usesConstant(value)
    }
}

/** Every class file of [this] jar, but the module descriptor and Java versions' variants, which Android never loads. */
private fun File.forEachClass(action: (ClassReader) -> Unit) = ZipFile(this).use { zip ->
    zip.entries().asSequence()
        .filter { it.name.endsWith(".class") && !it.name.startsWith("META-INF/") && it.name != "module-info.class" }
        .forEach { entry ->
            val bytes = zip.getInputStream(entry).use { it.readBytes() }
            try {
                action(ClassReader(bytes))
            } catch (e: IllegalArgumentException) {
                throw IllegalStateException("Cannot read ${entry.name} in $this", e)
            }
        }
}

private val String.dotted get() = replace('/', '.')

private val String.packageName get() = substringBeforeLast('/', "")

private val String.isResourceClass get() = substringAfterLast('/').let { it == "R" || it.startsWith("R$") }

/** The class an internal name or an array descriptor names; null for an array of primitives. */
private val String.elementClass: String?
    get() = if (!startsWith("[")) this
    else Type.getType(this).elementType.takeIf { it.sort == Type.OBJECT }?.internalName
