module orofil.imagemover {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.logging;
    requires org.json;
    requires javafx.graphics;


    opens orofil.imagemover to javafx.fxml;
    exports orofil.imagemover;
}