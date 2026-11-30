package com.gymmanagement.api.booking.service;

import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewItem;
import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewResponse;
import com.gymmanagement.api.booking.dto.TrainerReviewDtos.TrainerReviewStats;
import com.gymmanagement.api.booking.entity.Review;
import com.gymmanagement.api.booking.repository.ReviewRepository;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrainerReviewService {
    private final ReviewRepository reviewRepository;
    private final EntityManager entityManager;

    public TrainerReviewService(ReviewRepository reviewRepository, EntityManager entityManager) {
        this.reviewRepository = reviewRepository;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public TrainerReviewResponse findAll(String query, UUID trainerId, Integer rating) {
        List<ReviewRow> rows = queryReviewRows(query, trainerId, rating);
        double average = rows.isEmpty() ? 0
                : rows.stream().mapToInt(ReviewRow::ratingStars).average().orElse(0);
        TrainerReviewStats stats = new TrainerReviewStats(
                rows.size(),
                Math.round(average * 10.0) / 10.0,
                rows.stream().filter(r -> r.ratingStars() == 5).count(),
                rows.stream().filter(r -> r.comment() != null && !r.comment().isBlank()).count());
        List<TrainerReviewItem> items = rows.stream()
                .map(r -> new TrainerReviewItem(
                        r.id().toString(),
                        r.trainerId().toString(),
                        r.trainerName(),
                        r.trainerAvatarUrl(),
                        r.memberName(),
                        r.memberPhone(),
                        r.ratingStars(),
                        r.comment(),
                        r.createdAt()))
                .toList();
        return new TrainerReviewResponse(items, stats);
    }

    @Transactional(readOnly = true)
    public TrainerReviewItem findById(UUID reviewId) {
        return toItem(reviewRepository.findDetailById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đánh giá")));
    }

    private List<ReviewRow> queryReviewRows(String query, UUID trainerId, Integer rating) {
        var cb = entityManager.getCriteriaBuilder();
        var cq = cb.createQuery(ReviewRow.class);
        var root = cq.from(Review.class);
        var booking = root.join("booking", JoinType.INNER);
        var member = booking.join("member", JoinType.INNER);
        var trainer = booking.join("trainer", JoinType.INNER);
        var trainerAccount = trainer.join("account", JoinType.INNER);

        cq.select(cb.construct(
                ReviewRow.class,
                root.get("id"),
                trainer.get("id"),
                trainerAccount.get("displayName"),
                trainer.get("avatarUrl"),
                member.get("fullName"),
                member.get("phone"),
                root.get("ratingStars"),
                root.get("comment"),
                root.get("createdAt")));

        List<Predicate> predicates = new ArrayList<>();
        if (trainerId != null) {
            predicates.add(cb.equal(trainer.get("id"), trainerId));
        }
        if (rating != null) {
            predicates.add(cb.equal(root.get("ratingStars"), rating));
        }
        if (query != null && !query.isBlank()) {
            String escaped = query.trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            String pattern = "%" + escaped + "%";
            predicates.add(cb.or(
                    cb.like(cb.lower(member.get("fullName")), pattern, '\\'),
                    cb.like(cb.lower(member.get("phone")), pattern, '\\'),
                    cb.like(cb.lower(trainerAccount.get("displayName")), pattern, '\\'),
                    cb.like(cb.lower(root.get("comment")), pattern, '\\')));
        }
        if (!predicates.isEmpty()) {
            cq.where(cb.and(predicates.toArray(Predicate[]::new)));
        }
        cq.orderBy(cb.desc(root.get("createdAt")));
        return entityManager.createQuery(cq).getResultList();
    }

    private TrainerReviewItem toItem(Review review) {
        var booking = review.getBooking();
        return new TrainerReviewItem(review.getId().toString(), booking.getTrainer().getId().toString(),
                booking.getTrainer().getAccount().getDisplayName(), booking.getTrainer().getAvatarUrl(),
                booking.getMember().getFullName(), booking.getMember().getPhone(), review.getRatingStars(),
                review.getComment(), review.getCreatedAt());
    }

    public record ReviewRow(
            UUID id,
            UUID trainerId,
            String trainerName,
            String trainerAvatarUrl,
            String memberName,
            String memberPhone,
            int ratingStars,
            String comment,
            Instant createdAt) {
    }
}
