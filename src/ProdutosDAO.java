import java.sql.PreparedStatement;
import java.sql.Connection;
import javax.swing.JOptionPane;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

// Implementacao do cadastro e listagem de produtos
public class ProdutosDAO {
    private final Supplier<Connection> conexoes;
    private final Consumer<String> mensagens;

    public ProdutosDAO() {
        this(() -> new conectaDAO().connectDB(),
                mensagem -> JOptionPane.showMessageDialog(null, mensagem));
    }

    ProdutosDAO(Supplier<Connection> conexoes, Consumer<String> mensagens) {
        this.conexoes = conexoes;
        this.mensagens = mensagens;
    }
    
    Connection conn;
    PreparedStatement prep;
    ResultSet resultset;
    ArrayList<ProdutosDTO> listagem = new ArrayList<>();
    
    public void cadastrarProduto(ProdutosDTO produto) {
        try {
            conn = new conectaDAO().connectDB();
            String sql = "INSERT INTO produtos (nome, valor, status) VALUES (?, ?, ?)";
            prep = conn.prepareStatement(sql);
            prep.setString(1, produto.getNome());
            prep.setInt(2, produto.getValor());
            prep.setString(3, produto.getStatus());
            prep.executeUpdate();
            JOptionPane.showMessageDialog(null, "Produto cadastrado com sucesso!");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Erro ao cadastrar produto: " + e.getMessage());
        }
    }
    
    public ArrayList<ProdutosDTO> listarProdutos() {
        listagem = new ArrayList<>();
        try {
            conn = new conectaDAO().connectDB();
            String sql = "SELECT id, nome, valor, status FROM produtos";
            prep = conn.prepareStatement(sql);
            resultset = prep.executeQuery();
            while (resultset.next()) {
                ProdutosDTO produto = new ProdutosDTO();
                produto.setId(resultset.getInt("id"));
                produto.setNome(resultset.getString("nome"));
                produto.setValor(resultset.getInt("valor"));
                produto.setStatus(resultset.getString("status"));
                listagem.add(produto);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Erro ao listar produtos: " + e.getMessage());
        }
        return listagem;
    }

    public boolean venderProduto(int id) {
        int alterados;
        String sql = "UPDATE produtos SET status = 'Vendido' WHERE id = ?";
        try (Connection conexao = conexoes.get();
                PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setInt(1, id);
            alterados = comando.executeUpdate();
        } catch (Exception e) {
            mensagens.accept("Erro ao vender produto: " + e.getMessage());
            return false;
        }
        if (alterados == 0) {
            mensagens.accept("Venda não registrada. Verifique o ID informado.");
            return false;
        }
        mensagens.accept("Produto vendido com sucesso!");
        return true;
    }

    public ArrayList<ProdutosDTO> listarProdutosVendidos() {
        listagem = new ArrayList<>();
        try {
            conn = new conectaDAO().connectDB();
            String sql = "SELECT id, nome, valor, status FROM produtos WHERE status = 'Vendido'";
            prep = conn.prepareStatement(sql);
            resultset = prep.executeQuery();
            while (resultset.next()) {
                ProdutosDTO produto = new ProdutosDTO();
                produto.setId(resultset.getInt("id"));
                produto.setNome(resultset.getString("nome"));
                produto.setValor(resultset.getInt("valor"));
                produto.setStatus(resultset.getString("status"));
                listagem.add(produto);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Erro ao listar vendidos: " + e.getMessage());
        }
        return listagem;
    }
}
