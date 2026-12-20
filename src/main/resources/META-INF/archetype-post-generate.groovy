// set the executable flag on the mvnw and mvnw.cmd files
def mavenExecutable = new File(request.getOutputDirectory(), request.getArtifactId() + "/mvnw")
mavenExecutable.setExecutable(true, false)
mavenExecutable = new File(request.getOutputDirectory(), request.getArtifactId() + "/mvnw.cmd")
mavenExecutable.setExecutable(true, false)

def ideaDirectory = new File(request.getOutputDirectory(), request.getArtifactId() + '/dot-idea')
if (ideaDirectory.listFiles()?.length > 0) {
    ideaDirectory.renameTo(new File(request.getOutputDirectory(), request.getArtifactId() + '/.idea'))
} else {
    ideaDirectory.deleteDir()
}

// prepend apache-header.txt to all Java files
def headerText = new File(request.getOutputDirectory(), request.getArtifactId() + "/src/checkstyle/apache-header.txt").text
def javaDirectories = []
javaDirectories << new File(request.getOutputDirectory(), request.getArtifactId() + "/src/main/java")
javaDirectories << new File(request.getOutputDirectory(), request.getArtifactId() + "/src/test/java")

var testPackageFile = new File(request.getOutputDirectory(),
        request.getArtifactId() + "/src/test/java/" + request.package.replace('.', '/'))
var integrationPackageFile = new File(testPackageFile, "its")
if (request.properties['baseType'] in ["payara", "glassfish", "wildfly", "openliberty"]) {
    integrationPackageFile.mkdirs()
} else {
    // needs an application server
    new File(testPackageFile, "StarterIT.java").delete()
}

javaDirectories.each { it.eachFileRecurse {
    File javaFile ->
        if (javaFile.isFile() && javaFile.getName().endsWith(".java")) {
            def javaFileText = javaFile.text
            switch (request.properties['packagingType']) {
                case "war":
                    javaFileText = javaFileText.replace('JavaArchive', 'WebArchive')
                    break
                case "ear":
                    javaFileText = javaFileText.replace('JavaArchive', 'EnterpriseArchive')
                    break
            }
            javaFile.write(headerText + javaFileText)

            if (javaFile.getName().endsWith("IT.java")) {
                javaFile.renameTo(new File(integrationPackageFile, javaFile.getName()))
            }
        }
    }
}


def projectDirectory = new File(request.getOutputDirectory(), request.getArtifactId())

if (!request.properties['useShiro'].toBoolean()) {
    new File(projectDirectory, "src/main/webapp/WEB-INF/shiro.ini").delete()
}

if (!request.properties['useArquillianGraphene'].toBoolean()) {
    new File(projectDirectory, ".mvn/maven.config").delete()
}

if (request.properties['baseType'] == "quarkus") {
    // Quarkus serves web content from the classpath instead of src/main/webapp
    def webappDirectory = new File(projectDirectory, "src/main/webapp")
    def metaInfDirectory = new File(projectDirectory, "src/main/resources/META-INF")
    ["web.xml", "faces-config.xml"].each {
        new File(webappDirectory, "WEB-INF/" + it).renameTo(new File(metaInfDirectory, it))
    }
    def resourcesDirectory = new File(metaInfDirectory, "resources")
    resourcesDirectory.mkdirs()
    webappDirectory.listFiles().each { it.renameTo(new File(resourcesDirectory, it.getName())) }
    webappDirectory.deleteDir()

    def readme = new File(projectDirectory, "README.adoc")
    readme.write(readme.text.replace("./mvnw package server:dev", "./mvnw quarkus:dev"))
} else if (request.properties['packagingType'] != "war") {
    new File(projectDirectory, "src/main/webapp").deleteDir()
}

// pin dependabot-automerge.yml to the same commit/version used by this archetype's own workflow
def pinReferenceFile = new File(request.getOutputDirectory(), request.getArtifactId() + "/.github/dependabot-automerge.yml")
def pinMatcher = pinReferenceFile.text =~ /dependabot-automerge\.yml@([0-9a-fA-F]{40})\s*#\s*(\S+)/
pinMatcher.find()
def generatedWorkflow = new File(request.getOutputDirectory(),
        request.getArtifactId() + "/.github/workflows/dependabot-automerge.yml")
generatedWorkflow.write(generatedWorkflow.text.replaceFirst(
        /dependabot-automerge\.yml@main/,
        "dependabot-automerge.yml@${pinMatcher.group(1)} # ${pinMatcher.group(2)}"))
pinReferenceFile.delete()
