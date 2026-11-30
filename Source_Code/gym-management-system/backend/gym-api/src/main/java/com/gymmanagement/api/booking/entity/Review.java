package com.gymmanagement.api.booking.entity;

import com.gymmanagement.api.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "reviews", indexes = {
        @Index(name = "idx_reviews_created_at", columnList = "created_at"),
        @Index(name = "idx_reviews_rating_created", columnList = "rating_stars,created_at")
})
public class Review extends BaseEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false, unique = true)
    private Booking booking;

    @Column(name = "rating_stars", nullable = false)
    private int ratingStars;

    @Column(columnDefinition = "TEXT")
    private String comment;

    protected Review() {
    }

    public Review(Booking booking, int ratingStars, String comment) {
        if (ratingStars < 1 || ratingStars > 5) {
            throw new IllegalArgumentException("Số sao đánh giá phải từ 1 đến 5");
        }
        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new IllegalStateException("Chỉ có thể đánh giá buổi tập đã hoàn thành");
        }
        this.booking = booking;
        this.ratingStars = ratingStars;
        this.comment = comment;
    }

    public Booking getBooking() { return booking; }
    public int getRatingStars() { return ratingStars; }
    public String getComment() { return comment; }

    public void update(int ratingStars, String comment) {
        if (ratingStars < 1 || ratingStars > 5) {
            throw new IllegalArgumentException("Số sao đánh giá phải từ 1 đến 5");
        }
        this.ratingStars = ratingStars;
        this.comment = comment;
    }
}
