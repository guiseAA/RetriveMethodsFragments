package refactor;

//import org.kohsuke.github.GitHub;
import org.refactoringminer.api.RefactoringHandler;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.diff.ExtractOperationRefactoring;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.net.URI;
import java.io.BufferedReader;
import java.io.InputStreamReader;


import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.*;
import java.util.List;

public class RefactoringMinerExample {

    public static void main(String[] args) {
        try {
            
                   

        	GitHistoryRefactoringMinerImpl miner = new GitHistoryRefactoringMinerImpl();

            String csvFilePath = "C:\\Users\\w10\\eclipse-workspace\\refactor_NV_yes\\Tabela_resultado_TESTE.csv";
            String outputFilePath = "21082025_Output_AVA_YES_refactorings_output.txt";
            String outputCsvFilePath = "21082025_Output_AVA_YES_refactorings_output.csv";

            try (BufferedReader br = new BufferedReader(new FileReader(csvFilePath));
                 BufferedWriter writer = new BufferedWriter(new FileWriter(outputFilePath));
                 BufferedWriter csvWriter = new BufferedWriter(new FileWriter(outputCsvFilePath))) {

                csvWriter.write("SourceCodeMethod,fragment\n");

                String line;
                while ((line = br.readLine()) != null) {
                    String[] values = line.split(";");
                    if (values.length < 3) {
                        System.err.println("Formato de linha inválido: " + line);
                        continue;
                    }

                    String gitUrl = values[2].replace("\"", "").trim();
                    String childCommit = values[1].replace("\"", "").trim();
                    String parentCommit = values[0].replace("\"", "").trim();

                    processCommit(miner, gitUrl, childCommit, parentCommit, writer, csvWriter);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    


    private static void processCommit(GitHistoryRefactoringMinerImpl miner, String gitUrl, String childCommitId, String parentCommitId, BufferedWriter writer, BufferedWriter csvWriter) {
        try {
            System.out.println("Analizando commit parent: " + parentCommitId  + " and commit Child: " + childCommitId + " en repositorio: " + gitUrl);

            /*String repoName = extractOwnerRepo(gitUrl);
              System.out.println("gitUrl: " +  gitUrl);*/
            
            miner.detectAtCommit(gitUrl, childCommitId, new RefactoringHandler() {
                @Override
                public void handleModelDiff(String commitId, List<Refactoring> refactorings, UMLModelDiff modelDiff) {
                	System.out.println("Refactorings at (Class after reafctoring): " + childCommitId);
                    for (Refactoring ref : refactorings) {
                        if (ref instanceof ExtractOperationRefactoring extractRef) {
                            System.out.println(ref);

                            CodeRange fragmentSourceRange = extractRef.getExtractedCodeRangeFromSourceOperation();
                            CodeRange methodBeforeExtraction = extractRef.getSourceOperationCodeRangeBeforeExtraction();

                            try {
                                writer.write("Refactorização detectada (Extract Method):");
                                writer.newLine();

                                writeCode(writer, methodBeforeExtraction, gitUrl, parentCommitId, csvWriter, 0);
                                writeCode(writer, fragmentSourceRange, gitUrl, parentCommitId, csvWriter, 1);

                            } catch (IOException e) {
                                e.printStackTrace();
                            }
                        }
                    }
                }
            }, 10);

        } catch (Exception e) {
            System.err.println("Erro analizando commits " + childCommitId + " -> " + parentCommitId + ": " + e.getMessage());
        }
    }

    private static void writeCode(BufferedWriter writer,
                                  CodeRange codeRange,
                                  String gitUrl,
                                  String CommitId,
                                  BufferedWriter csvWriter,
                                  int indicador) throws IOException {
        try {
            String[] parts = gitUrl.replace("https://github.com/", "").split("/");
            if (parts.length < 2) return;

            String owner = parts[0];
            String repo = parts[1].replace(".git", "");
            String fileUrl = "https://raw.githubusercontent.com/" + owner + "/" + repo + "/" + CommitId + "/" + codeRange.getFilePath();

            System.out.println("fileUrl:" + fileUrl);

            List<String> lines;
            try (BufferedReader reader = new BufferedReader(
                     new InputStreamReader(
                         URI.create(fileUrl).toURL().openStream()))) {

                lines = reader.lines().toList();
            }

            int startLine = codeRange.getStartLine() - 1;
            int endLine = codeRange.getEndLine();
            int startColumn = codeRange.getStartColumn();
            int endColumn = codeRange.getEndColumn();

            writer.write("Projeto: " + repo); writer.newLine();
            writer.write("Arquivo Java: " + codeRange.getFilePath()); writer.newLine();
            writer.write("GitHub: " + gitUrl); writer.newLine();
            writer.write("Commit : " + CommitId); writer.newLine();
            writer.write("Linhas de código " + (startLine + 1) + " até " + endLine); writer.newLine();
            writer.write("Colunas " + startColumn + " até " + endColumn); writer.newLine();

            StringBuilder sourceCodeFocus = new StringBuilder();

            for (int i = startLine; i < endLine && i < lines.size(); i++) {
                String line = lines.get(i);
                if (i == startLine && startColumn > 0 && startColumn <= line.length()) {
                    line = line.substring(startColumn - 1);
                }
                if (i == endLine - 1 && endColumn > 0 && endColumn <= line.length()) {
                    line = line.substring(0, endColumn);
                }
                sourceCodeFocus.append(line).append("\n");
                writer.write(line); writer.newLine();
            }
            writer.newLine();

            String codeCleaned = sourceCodeFocus.toString().replace("\"", "\"\"");

            if (indicador == 0) {
                csvWriter.write("\"" + codeCleaned + "\",");
            } else {
                csvWriter.write("\"" + codeCleaned + "\"\n");
            }

            JsonObject jsonObj = new JsonObject();
            if (indicador == 0) {
                jsonObj.addProperty("source_method", sourceCodeFocus.toString().trim());
            } else {
                jsonObj.addProperty("fragment", sourceCodeFocus.toString().trim());
            }

            try (BufferedWriter jsonWriter = new BufferedWriter(new FileWriter("saida.jsonl", true))) {
                Gson gson = new Gson();
                jsonWriter.write(gson.toJson(jsonObj));
                jsonWriter.newLine();
            }

        } catch (IOException e) {
            writer.write("Erro ao processar o arquivo: " + codeRange.getFilePath());
            writer.newLine();
        }
    }
}


