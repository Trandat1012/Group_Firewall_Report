package com.gymmanagement.api.booking.repository;

import com.gymmanagement.api.booking.entity.Review;
import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, UUID>, JpaSpecificationExecutor<Review> {
    Optional<Review> findByBookingId(UUID bookingId);
    List<Review> findByBookingIdIn(Collection<UUID> bookingIds);
    List<Review> findByBookingTrainerIdOrderByCreatedAtDesc(UUID trainerId);

    @Override
    @EntityGraph(attributePaths = {"booking", "booking.member", "booking.trainer", "booking.trainer.account"})
    List<Review> findAll(Specification<Review> spec, Sort sort);

    @EntityGraph(attributePaths = {"booking", "booking.member", "booking.trainer", "booking.trainer.account"})
    List<Review> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"booking", "booking.member", "booking.trainer", "booking.trainer.account"})
    Optional<Review> findDetailById(UUID id);

    @Query("""
            select r.booking.trainer.id, avg(r.ratingStars), count(r)
            from Review r
            where r.booking.trainer.id in :trainerIds
            group by r.booking.trainer.id
            """)
    List<Object[]> summarizeByTrainerIds(@Param("trainerIds") Collection<UUID> trainerIds);
}
