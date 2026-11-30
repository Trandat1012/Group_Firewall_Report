const memberForm = document.querySelector('.member-form');

if (memberForm) {
  const submitButton = memberForm.querySelector('button[type="submit"]');
  let submitting = false;

  memberForm.addEventListener('submit', (event) => {
    if (submitting) {
      event.preventDefault();
      return;
    }

    if (!memberForm.checkValidity()) {
      event.preventDefault();
      memberForm.reportValidity();
      return;
    }

    submitting = true;
    if (submitButton) {
      submitButton.disabled = true;
      submitButton.textContent = submitButton.dataset.submittingLabel || 'Đang lưu...';
    }
  });
}
