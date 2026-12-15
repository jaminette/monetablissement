package mon_etab.ci.projet_mon_etab_v11;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class Application {

	public static void main(String[] args) {
		// Suit l'ordre d'adresses du système (IPv6 compris) : sur certains réseaux, PayDunya n'est joignable qu'en IPv6
		if (System.getProperty("java.net.preferIPv6Addresses") == null) {
			System.setProperty("java.net.preferIPv6Addresses", "system");
		}
		SpringApplication.run(Application.class, args);
	}

}
