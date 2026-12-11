import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

public class ProdutosDAOVendaTest {
    public static void main(String[] args) {
        produtoInexistente();
        vendaConfirmada();
        falhaAoExecutar();
        falhaAoPreparar();
        conexaoIndisponivel();
        chamadasIndependentes();
        System.out.println("6 testes de venda passaram.");
    }

    private static void produtoInexistente() {
        JdbcFalso jdbc = new JdbcFalso(0);
        List<String> mensagens = new ArrayList<>();
        boolean vendido = new ProdutosDAO(jdbc::conexao, mensagens::add).venderProduto(99);
        verificar(!vendido, "ID inexistente não pode retornar sucesso");
        verificar(mensagens.equals(Arrays.asList("Venda não registrada. Verifique o ID informado.")),
                "ID inexistente deve gerar somente o aviso de venda não registrada");
        verificar(jdbc.id == 99 && jdbc.execucoes == 1, "O ID deve ser enviado uma única vez ao UPDATE");
        jdbc.verificarFechamento();
    }

    private static void vendaConfirmada() {
        JdbcFalso jdbc = new JdbcFalso(1);
        List<String> mensagens = new ArrayList<>();
        boolean vendido = new ProdutosDAO(jdbc::conexao, mensagens::add).venderProduto(7);
        verificar(vendido, "Uma linha alterada deve confirmar a venda");
        verificar(mensagens.equals(Arrays.asList("Produto vendido com sucesso!")),
                "Venda válida deve gerar uma única confirmação");
        verificar(jdbc.sql.equals("UPDATE produtos SET status = 'Vendido' WHERE id = ?"),
                "O UPDATE deve manter o filtro parametrizado pelo ID");
        verificar(jdbc.indice == 1 && jdbc.id == 7, "O parâmetro deve preservar o ID solicitado");
        jdbc.verificarFechamento();
    }

    private static void falhaAoExecutar() {
        JdbcFalso jdbc = new JdbcFalso(1);
        jdbc.erroExecucao = true;
        List<String> mensagens = new ArrayList<>();
        verificar(!new ProdutosDAO(jdbc::conexao, mensagens::add).venderProduto(7),
                "Falha SQL não pode retornar sucesso");
        verificar(mensagens.equals(Arrays.asList("Erro ao vender produto: falha de teste")),
                "Falha SQL deve gerar somente a mensagem de erro");
        jdbc.verificarFechamento();
    }

    private static void falhaAoPreparar() {
        JdbcFalso jdbc = new JdbcFalso(1);
        jdbc.erroPreparo = true;
        List<String> mensagens = new ArrayList<>();
        verificar(!new ProdutosDAO(jdbc::conexao, mensagens::add).venderProduto(7),
                "Falha ao preparar não pode retornar sucesso");
        verificar(jdbc.conexaoFechada && jdbc.execucoes == 0,
                "A conexão deve fechar mesmo sem criar o comando");
        verificar(mensagens.size() == 1 && mensagens.get(0).startsWith("Erro ao vender produto:"),
                "Falha ao preparar deve informar o erro");
    }

    private static void conexaoIndisponivel() {
        List<String> mensagens = new ArrayList<>();
        verificar(!new ProdutosDAO(() -> null, mensagens::add).venderProduto(7),
                "Conexão indisponível não pode confirmar venda");
        verificar(mensagens.size() == 1 && mensagens.get(0).startsWith("Erro ao vender produto:"),
                "Conexão indisponível deve informar o erro");
    }

    private static void chamadasIndependentes() {
        JdbcFalso primeiro = new JdbcFalso(1);
        JdbcFalso segundo = new JdbcFalso(0);
        List<JdbcFalso> conexoes = new ArrayList<>(Arrays.asList(primeiro, segundo));
        Supplier<Connection> fornecedor = () -> conexoes.remove(0).conexao();
        List<String> mensagens = new ArrayList<>();
        ProdutosDAO dao = new ProdutosDAO(fornecedor, mensagens::add);
        verificar(dao.venderProduto(1), "A primeira chamada deve confirmar a venda");
        verificar(!dao.venderProduto(2), "A segunda chamada não pode reutilizar o sucesso anterior");
        verificar(primeiro.id == 1 && segundo.id == 2 && conexoes.isEmpty(),
                "Cada chamada deve obter sua própria conexão e usar o ID correto");
        verificar(mensagens.size() == 2, "Cada chamada deve emitir uma única mensagem");
        primeiro.verificarFechamento();
        segundo.verificarFechamento();
    }

    private static void verificar(boolean condicao, String mensagem) {
        if (!condicao) throw new AssertionError(mensagem);
    }

    private static class JdbcFalso {
        final int alterados;
        int id, indice, execucoes;
        String sql;
        boolean conexaoFechada, comandoFechado, erroExecucao, erroPreparo;

        JdbcFalso(int alterados) { this.alterados = alterados; }

        Connection conexao() {
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class}, (proxy, metodo, args) -> {
                        switch (metodo.getName()) {
                            case "prepareStatement":
                                sql = (String) args[0];
                                if (erroPreparo) throw new SQLException("falha de teste");
                                return comando();
                            case "close": conexaoFechada = true; return null;
                            default: throw new UnsupportedOperationException(metodo.getName());
                        }
                    });
        }

        PreparedStatement comando() {
            return (PreparedStatement) Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(),
                    new Class<?>[]{PreparedStatement.class}, (proxy, metodo, args) -> {
                        switch (metodo.getName()) {
                            case "setInt": indice = (Integer) args[0]; id = (Integer) args[1]; return null;
                            case "executeUpdate":
                                execucoes++;
                                if (erroExecucao) throw new SQLException("falha de teste");
                                return alterados;
                            case "close": comandoFechado = true; return null;
                            default: throw new UnsupportedOperationException(metodo.getName());
                        }
                    });
        }

        void verificarFechamento() {
            verificar(conexaoFechada && comandoFechado, "Conexão e comando devem ser fechados");
        }
    }
}
