package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Message;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    // Tous les messages envoyés par un utilisateur, triés du plus récent au plus ancien
    List<Message> findByExpediteurOrderByDateEnvoiDesc(Utilisateur expediteur);

    // Tous les messages reçus par un utilisateur, triés du plus récent au plus ancien
    List<Message> findByDestinataireOrderByDateEnvoiDesc(Utilisateur destinataire);

    // Conversation entre deux utilisateurs, triée par date croissante
    List<Message> findByExpediteurAndDestinataireOrderByDateEnvoiAsc(Utilisateur expediteur, Utilisateur destinataire);

    // Conversation entre deux utilisateurs (dans les deux sens)
    List<Message> findByExpediteurAndDestinataireOrDestinataireAndExpediteurOrderByDateEnvoiAsc(
            Utilisateur expediteur1, Utilisateur destinataire1,
            Utilisateur expediteur2, Utilisateur destinataire2
    );
}
