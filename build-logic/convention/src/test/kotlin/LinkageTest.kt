import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Handle
import org.objectweb.asm.Label
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LinkageTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val platform by lazy {
        jar(
            "android.jar",
            type("java/lang/Object", superName = null, members = listOf("<init>:()V", "hashCode:()I")),
            type("android/view/View"),
        )
    }
    private val library by lazy {
        jar(
            "lib.jar",
            type("lib/Base", members = listOf("old:()V")),
            type("lib/Face", members = listOf("face:()V")),
            type("lib/Api", superName = "lib/Base", interfaces = listOf("lib/Face"), members = listOf("SIZE:I")),
            type("lib/Sub", superName = "org/optional/Base"),
        )
    }

    private val gone = problem("method void lib.Api.gone()")

    private fun problems(vararg caller: ByteArray) =
        Linkage.problems(listOf(jar("app.jar", *caller), library), listOf(platform))

    @Test
    fun `members the library has, its own or inherited from a superclass, an interface or the platform, pass`() {
        val problems = problems(
            caller {
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, "lib/Api", "old", "()V", false)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, "lib/Api", "face", "()V", false)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, "lib/Api", "hashCode", "()I", false)
                visitFieldInsn(Opcodes.GETSTATIC, "lib/Api", "SIZE", "I")
            },
        )

        assertEquals(emptyList<LinkageProblem>(), problems)
    }

    @Test
    fun `a method the library no longer has is reported with its caller`() {
        val problems = problems(
            caller { visitMethodInsn(Opcodes.INVOKESTATIC, "lib/Api", "gone", "(Ljava/lang/String;)I", false) },
        )

        assertEquals(listOf(problem("method int lib.Api.gone(java.lang.String)")), problems)
    }

    @Test
    fun `a field the library no longer has is reported`() {
        val problems = problems(caller { visitFieldInsn(Opcodes.GETSTATIC, "lib/Api", "LIMIT", "J") })

        assertEquals(listOf(problem("field long lib.Api.LIMIT")), problems)
    }

    @Test
    fun `a class missing from a package the classpath has is reported, wherever the caller names it`() {
        val problems = problems(
            caller {
                val start = Label()
                val end = Label()
                visitTryCatchBlock(start, end, end, "lib/Failure")
                visitLabel(start)
                visitTypeInsn(Opcodes.NEW, "lib/Gone")
                visitLdcInsn(Type.getObjectType("lib/Constant"))
                visitLabel(end)
            },
            type("app/Impl", superName = "lib/Old", interfaces = listOf("lib/OldFace")),
        )

        assertEquals(
            listOf("class lib.Constant", "class lib.Failure", "class lib.Gone").map { problem(it) } +
                listOf("class lib.Old", "class lib.OldFace").map { problem(it, caller = "app.Impl") },
            problems,
        )
    }

    @Test
    fun `a method handle to a method the library no longer has is reported`() {
        val factory = Handle(
            Opcodes.H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory", "metafactory",
            "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;" +
                "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)" +
                "Ljava/lang/invoke/CallSite;",
            false,
        )
        val gone = Handle(Opcodes.H_INVOKESTATIC, "lib/Api", "gone", "()V", false)
        val run = Type.getType("()V")
        val problems = problems(
            caller { visitInvokeDynamicInsn("run", "()Ljava/lang/Runnable;", factory, run, gone, run) },
        )

        assertEquals(listOf(problem("method void lib.Api.gone()")), problems)
    }

    @Test
    fun `optional dependencies, the framework, resource classes and members of unknown hierarchies are not judged`() {
        val problems = problems(
            caller {
                visitTypeInsn(Opcodes.NEW, "org/optional/Thing")
                visitTypeInsn(Opcodes.NEW, "android/view/Hidden")
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, "android/view/View", "gone", "()V", false)
                visitFieldInsn(Opcodes.GETSTATIC, "lib/R\$id", "title", "I")
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, "lib/Sub", "fromOptionalBase", "()V", false)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, "[Llib/Api;", "clone", "()Ljava/lang/Object;", false)
            },
        )

        assertEquals(emptyList<LinkageProblem>(), problems)
    }

    @Test
    fun `an allowed problem passes, and its reason is a comment`() {
        val verdict = LinkageVerdict(listOf(gone), "# Never runs: the engine keeps Cronet off.\n${gone.entry}\n")

        assertTrue(verdict.passed)
    }

    @Test
    fun `a problem not allowed fails, naming its jar, its caller and what is missing`() {
        val verdict = LinkageVerdict(listOf(gone), "")

        assertFalse(verdict.passed)
        assertTrue(verdict.message("allowed.txt").contains("app.jar\n    app.Caller.run -> method void lib.Api.gone()"))
    }

    @Test
    fun `an allowed entry that matches nothing any more fails`() {
        val verdict = LinkageVerdict(emptyList(), gone.entry)

        assertFalse(verdict.passed)
        assertTrue(verdict.message("allowed.txt").contains("allowed.txt allows what no longer happens"))
    }

    private fun problem(missing: String, caller: String = "app.Caller.run") = LinkageProblem("app.jar", caller, missing)

    /** `app/Caller`, whose `run()` holds [code]. */
    private fun caller(code: MethodVisitor.() -> Unit) = type("app/Caller", code = code)

    /** A class file: [members] are `name:descriptor`; [code], if any, is the body of a method `run()V`. */
    private fun type(
        name: String,
        superName: String? = "java/lang/Object",
        interfaces: List<String> = emptyList(),
        members: List<String> = emptyList(),
        code: (MethodVisitor.() -> Unit)? = null,
    ): ByteArray {
        val writer = ClassWriter(0)
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, name, null, superName, interfaces.toTypedArray())
        members.map { it.split(':') }.forEach { (member, descriptor) ->
            if (descriptor.startsWith("(")) {
                writer.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, member, descriptor, null, null)
                    .visitEnd()
            } else {
                writer.visitField(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, member, descriptor, null, null).visitEnd()
            }
        }
        if (code != null) {
            writer.visitMethod(Opcodes.ACC_PUBLIC, "run", "()V", null, null).apply {
                visitCode()
                code()
                visitInsn(Opcodes.RETURN)
                visitMaxs(8, 8)
                visitEnd()
            }
        }
        writer.visitEnd()
        return writer.toByteArray()
    }

    private fun jar(name: String, vararg classes: ByteArray): File = temp.root.resolve(name).also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            classes.forEach { bytes ->
                zip.putNextEntry(ZipEntry(ClassReader(bytes).className + ".class"))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }
}
