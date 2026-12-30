def actualFiles = new File(basedir, "target/docs").list().sort()
println("Files in the output directory: " + actualFiles)

if (actualFiles != ["index.html", "notes.html"]) {
    throw new Exception("Unexpected files: " + actualFiles)
}

if (!new File(basedir, "target/docs/index.html").text.contains("This is the guide.")) {
    throw new Exception("The excluded document was converted")
}

return true
