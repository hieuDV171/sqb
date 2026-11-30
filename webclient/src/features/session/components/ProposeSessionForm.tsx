import {useEffect, useLayoutEffect, useRef, useState} from 'react';
import { AlertDialog } from '@base-ui/react/alert-dialog';
import {
  ArrowLeft,
  ArrowRight,
  BookOpen,
  Bot,
  Check,
  CheckCircle2,
  Gamepad2,
  HelpCircle,
  ImageIcon,
  Loader2,
  PencilLine,
  Plus,
  RotateCcw,
  Send,
  Trash2,
  User,
  X,
} from 'lucide-react';
import {cn} from '@/lib/utils';
import { getActionErrorMessage } from '@/lib/errorMessage';
import { ActionError } from '@/components/ui/action-error';
import { useSessionFormError } from '../hooks/useSessionFormError';
import {CustomSelect} from '@/components/ui/custom-select';
import {Badge} from '@/components/ui/badge';
import {Button} from '@/components/ui/button';
import {Input} from '@/components/ui/input';
import {Textarea} from '@/components/ui/textarea';
import {mediaService} from '@/services/mediaService';
import {toast} from '@/stores/useToastStore';
import type {ProposeSessionRequest, ProposeSessionResponse, QuestionProposeDto,} from '../types/session.types';
import { useEnrolledCourseClasses } from '../hooks/useEnrolledCourseClasses';
import { useSessionMutations } from '../hooks/useSessionMutations';
import { QuestionDifficultySelect } from './QuestionDifficultySelect';
import { QuestionTopicSelect } from './QuestionTopicSelect';
import { ProposalQuestionList } from './ProposalQuestionList';
import { createDraftAutosave } from '../lib/draftAutosave';

interface ProposeSessionFormProps {
  onSuccessNavigate?: () => void;
  onViewMySubmissions?: () => void;
}

const DRAFT_KEY = 'sqb_propose_session_draft_v3';

interface SessionDraft {
  selectedCourseClassId: number | null;
  title: string;
  content: string;
  sourceUrl: string;
  questions: QuestionProposeDto[];
}

function getQuestionIssue(question: QuestionProposeDto, index: number) {
  if (!question.content.trim()) {
    return { target: `proposal-question-${index}`, message: 'Nhập nội dung đề bài.' };
  }
  if (question.options.length < 2) {
    return { target: `proposal-options-${index}`, message: 'Câu hỏi phải có ít nhất 2 đáp án lựa chọn.' };
  }
  const blankOption = question.options.find((option) => !option.text.trim());
  if (blankOption) {
    return { target: `proposal-option-${index}-${blankOption.key}`, message: `Nhập nội dung đáp án ${blankOption.key}.` };
  }
  if (!question.options.some((option) => option.isCorrect)) {
    return { target: `proposal-options-${index}`, message: 'Chọn ít nhất 1 đáp án đúng.' };
  }
  const { confidence } = question;
  if (confidence == null || !Number.isFinite(confidence) || confidence < 0 || confidence > 4) {
    return { target: `confidence-${index}`, message: 'Độ tự tin phải nằm trong khoảng 0.00 đến 4.00.' };
  }
}

export const ProposeSessionForm: React.FC<ProposeSessionFormProps> = ({
  onSuccessNavigate,
  onViewMySubmissions,
}) => {
  const courseClassQuery = useEnrolledCourseClasses();
  const { data: courseClasses = [], isLoading: isLoadingCourseClasses } = courseClassQuery;
  const { proposeMutation, predictGame2Mutation } = useSessionMutations();

  const [requestedCourseClassId, setRequestedCourseClassId] = useState<number | null>(null);
  const selectedCourseClass = courseClasses.find((courseClass) =>
    courseClass.canPropose && courseClass.courseClassId === requestedCourseClassId
  ) ?? courseClasses.find((courseClass) => courseClass.canPropose);
  const selectedCourseClassId = courseClasses.length === 0
    ? requestedCourseClassId
    : selectedCourseClass?.courseClassId ?? null;
  const formError = useSessionFormError();
  const [submitError, setSubmitError] = useState<string>();
  const [draftError, setDraftError] = useState<string>();
  const [title, setTitle] = useState('');
  const [content, setContent] = useState('');
  const [sourceUrl, setSourceUrl] = useState('');

  const [questions, setQuestions] = useState<QuestionProposeDto[]>([
    createEmptyQuestion(),
  ]);
  const [qIndex, setQuestionIndex] = useState(0);
  const [questionFocus, setQuestionFocus] = useState<{ target: string }>();
  const q = questions[qIndex];
  const questionIssues = questions.map(getQuestionIssue);

  const [uploadingMedia, setUploadingMedia] = useState<{ index: number; target: string } | null>(null);
  const [failedUpload, setFailedUpload] = useState<{ index: number; target: string }>();
  const uploadingTarget = uploadingMedia?.target;
  const uploadInFlight = useRef(false);
  const submitInFlight = useRef(false);
  const [draftAutosave] = useState(() => createDraftAutosave<SessionDraft>(DRAFT_KEY));
  const draftWasEdited = useRef(false);
  const [verifyingMedia, setVerifyingMedia] = useState(false);
  const [deleteIndex, setDeleteIndex] = useState<number | null>(null);

  // Game 2 Modal state
  const [isGame2ModalOpen, setIsGame2ModalOpen] = useState(false);
  const [predictedLlmCount, setPredictedLlmCount] = useState<number>(0);
  const [predictedHumanCount, setPredictedHumanCount] = useState<number>(0);

  // Success Response modal
  const [successResponse, setSuccessResponse] = useState<{
    session: ProposeSessionResponse;
    game2Predicted?: boolean;
    game2Error?: string;
    predLlm?: number | null;
    predHuman?: number | null;
  } | null>(null);

  // Draft auto-save state
  const [draftInfo, setDraftInfo] = useState<{ updatedAt: string } | null>(() => {
    try {
      const raw = localStorage.getItem(DRAFT_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed && (parsed.title || parsed.questions?.length > 1 || parsed.questions?.[0]?.content)) {
          return { updatedAt: new Date(parsed.updatedAt || Date.now()).toLocaleString('vi-VN') };
        }
      }
    } catch {
      // A malformed or inaccessible draft cannot be restored.
    }
    return null;
  });
  const [zoomedImage, setZoomedImage] = useState<string | null>(null);

  const getOptionKey = (idx: number) => String.fromCharCode(65 + idx);

  useLayoutEffect(() => {
    if (questionFocus) document.getElementById(questionFocus.target)?.focus();
  }, [questionFocus]);

  const openQuestion = (index: number, target = 'proposal-editor-heading') => {
    setQuestionIndex(index);
    setQuestionFocus({ target });
  };

  function createEmptyQuestion(): QuestionProposeDto {
    return {
      content: '',
      mediaUrls: [],
      options: [
        { key: 'A', text: '', isCorrect: true, mediaUrl: '' },
        { key: 'B', text: '', isCorrect: false, mediaUrl: '' },
        { key: 'C', text: '', isCorrect: false, mediaUrl: '' },
        { key: 'D', text: '', isCorrect: false, mediaUrl: '' },
      ],
      explanation: '',
      llmGenerated: false,
      confidence: 3.5,
    };
  }

  // Keep an untouched existing draft available until the user restores/discards it.
  useEffect(() => {
    if (successResponse || submitInFlight.current) return draftAutosave.cancel;
    const hasData =
      title.trim() ||
      content.trim() ||
      sourceUrl.trim() ||
      questions.some((q) => q.content.trim() || q.explanation?.trim() || q.mediaUrls?.length
        || q.options.some((option) => option.text.trim() || option.mediaUrl?.trim()));

    if (!hasData) {
      if (draftWasEdited.current) {
        draftAutosave.clear();
        draftWasEdited.current = false;
      }
      return draftAutosave.cancel;
    }

    draftWasEdited.current = true;
    draftAutosave.schedule({ selectedCourseClassId, title, content, sourceUrl, questions });
    return draftAutosave.cancel;
  }, [selectedCourseClassId, title, content, sourceUrl, questions, successResponse, draftAutosave]);

  const handleRestoreDraft = () => {
    if (uploadInFlight.current) return;
    setDraftError(undefined);
    try {
      const raw = localStorage.getItem(DRAFT_KEY);
      if (!raw) return;
      const parsed = JSON.parse(raw);
      if (parsed.selectedCourseClassId) setRequestedCourseClassId(parsed.selectedCourseClassId);
      if (parsed.title) setTitle(parsed.title);
      if (parsed.content) setContent(parsed.content);
      if (parsed.sourceUrl) setSourceUrl(parsed.sourceUrl);
      if (parsed.questions && Array.isArray(parsed.questions) && parsed.questions.length > 0) {
        setQuestions(parsed.questions);
        setQuestionIndex(0);
        formError.clear();
      }
      setDraftInfo(null);
      toast.success('Đã khôi phục dữ liệu bản nháp phiên thành công!');
    } catch {
      setDraftError('Không thể khôi phục bản nháp. Hãy thử lại hoặc bỏ qua bản nháp này.');
    }
  };

  const handleDiscardDraft = () => {
    draftAutosave.clear();
    setDraftError(undefined);
    setDraftInfo(null);
    toast.info('Đã hủy bỏ bản nháp cũ');
  };

  const llmQuestionsCount = questions.filter((q) => q.llmGenerated).length;
  const humanQuestionsCount = questions.length - llmQuestionsCount;

  const handleAddQuestion = () => {
    formError.clear('proposal-questions');
    setQuestions((current) => [...current, createEmptyQuestion()]);
    openQuestion(questions.length);
    toast.info(`Đã thêm câu hỏi #${questions.length + 1}`);
  };

  const handleConfirmDelete = () => {
    if (deleteIndex === null || uploadInFlight.current) return;
    if (questions.length <= 1) {
      formError.show('proposal-questions', 'Phiên đề xuất phải chứa ít nhất 1 câu hỏi.');
      setDeleteIndex(null);
      return;
    }
    formError.clear();
    const updated = questions.filter((_, idx) => idx !== deleteIndex);
    setQuestions(updated);
    openQuestion(Math.min(deleteIndex, updated.length - 1));
    toast.success(`Đã xóa câu hỏi #${deleteIndex + 1}`);
    setDeleteIndex(null);
  };

  const updateQuestion = (index: number, update: (question: QuestionProposeDto) => QuestionProposeDto) => {
    setQuestions((current) => current.map((question, i) => i === index ? update(question) : question));
  };

  const handleUpdateQuestion = <Field extends keyof QuestionProposeDto>(
    index: number,
    field: Field,
    value: QuestionProposeDto[Field],
  ) => {
    if (field === 'content') formError.clear(`proposal-question-${index}`);
    if (field === 'confidence') formError.clear(`confidence-${index}`);
    updateQuestion(index, (question) => ({ ...question, [field]: value }));
  };

  const handleUploadQuestionImage = async (qIndex: number, file: File) => {
    if (uploadInFlight.current) return;
    const targetKey = `q-${qIndex}`;
    formError.clear(targetKey);
    if (!file.type.startsWith('image/')) {
      formError.show(targetKey, 'Chỉ hỗ trợ tệp hình ảnh (PNG, JPG, WebP).');
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      formError.show(targetKey, 'Dung lượng tệp tối đa là 10 MB.');
      return;
    }

    await uploadMedia(qIndex, targetKey, file, 'Không thể tải ảnh câu hỏi lên.', (question, url) => ({
      ...question,
      mediaUrls: [...(question.mediaUrls ?? []), url],
    }));
  };

  const handleUploadOptionImage = async (qIndex: number, optKey: string, file: File) => {
    if (uploadInFlight.current) return;
    const targetKey = `opt-${qIndex}-${optKey}`;
    formError.clear(targetKey);
    if (!file.type.startsWith('image/')) {
      formError.show(targetKey, 'Chỉ hỗ trợ tệp hình ảnh.');
      return;
    }
    await uploadMedia(qIndex, targetKey, file, 'Không thể tải ảnh đáp án lên.', (question, url) => ({
      ...question,
      options: question.options.map((option) => option.key === optKey ? { ...option, mediaUrl: url } : option),
    }));
  };

  const uploadMedia = async (
    index: number,
    target: string,
    file: File,
    errorMessage: string,
    attach: (question: QuestionProposeDto, url: string) => QuestionProposeDto,
  ) => {
    uploadInFlight.current = true;
    setUploadingMedia({ index, target });
    try {
      const { publicUrl } = await mediaService.uploadViaPresign(file, 'QUESTION');
      if (publicUrl) {
        updateQuestion(index, (question) => attach(question, publicUrl));
        toast.success('Đã tải ảnh lên thành công!');
      }
    } catch (err) {
      formError.show(target, getActionErrorMessage(err, errorMessage));
      setFailedUpload({ index, target });
    } finally {
      uploadInFlight.current = false;
      setUploadingMedia(null);
    }
  };

  const handleAddOption = (qIndex: number) => {
    formError.clear(`proposal-options-${qIndex}`);
    const nextKey = getOptionKey(questions[qIndex].options.length);
    updateQuestion(qIndex, (question) => ({
      ...question,
      options: [...question.options, { key: nextKey, text: '', isCorrect: false, mediaUrl: '' }],
    }));
    toast.info(`Đã thêm đáp án ${nextKey} vào câu hỏi #${qIndex + 1}`);
  };

  const handleRemoveOption = (qIndex: number, optIndex: number) => {
    if (uploadInFlight.current) return;
    const currentOpts = questions[qIndex].options;
    if (currentOpts.length <= 2) {
      formError.show(`proposal-options-${qIndex}`, 'Phải giữ ít nhất 2 đáp án lựa chọn.');
      return;
    }
    formError.clear();
    const removedKey = currentOpts[optIndex].key;
    updateQuestion(qIndex, (question) => ({
      ...question,
      options: question.options.filter((_, i) => i !== optIndex).map((opt, i) => ({ ...opt, key: getOptionKey(i) })),
    }));
    toast.info(`Đã xóa đáp án ${removedKey} khỏi câu hỏi #${qIndex + 1}`);
  };

  const handleRemoveOptionImage = (qIndex: number, optKey: string) => {
    updateQuestion(qIndex, (question) => ({
      ...question,
      options: question.options.map((opt) => opt.key === optKey ? { ...opt, mediaUrl: undefined } : opt),
    }));
    toast.info(`Đã gỡ ảnh đính kèm của đáp án ${optKey}`);
  };

  const handleToggleCorrectOption = (qIndex: number, optKey: string) => {
    formError.clear(`proposal-options-${qIndex}`);
    updateQuestion(qIndex, (question) => ({
      ...question,
      options: question.options.map((opt) => opt.key === optKey ? { ...opt, isCorrect: !opt.isCorrect } : opt),
    }));
  };

  const handleUpdateOptionText = (qIndex: number, optKey: string, text: string) => {
    formError.clear(`proposal-option-${qIndex}-${optKey}`);
    updateQuestion(qIndex, (question) => ({
      ...question,
      options: question.options.map((opt) => opt.key === optKey ? { ...opt, text } : opt),
    }));
  };

  const validateForm = (): boolean => {
    formError.clear();
    setSubmitError(undefined);
    if (!courseClasses.some((courseClass) => courseClass.courseClassId === selectedCourseClassId && courseClass.canPropose)) {
      formError.show('proposal-course-class', 'Vui lòng chọn lớp học phần thuộc học kỳ hiện tại.', true);
      return false;
    }
    if (!title.trim()) {
      formError.show('proposal-title', 'Vui lòng nhập tiêu đề phiên đề xuất.', true);
      return false;
    }
    if (questions.length < 3) {
      formError.show('proposal-questions', 'Mỗi phiên đề xuất cần ít nhất 3 câu hỏi.', true);
      return false;
    }

    const invalidIndex = questionIssues.findIndex(Boolean);
    const issue = questionIssues[invalidIndex];
    if (issue) {
      setIsGame2ModalOpen(false);
      formError.show(issue.target, issue.message);
      openQuestion(invalidIndex, issue.target);
      return false;
    }
    return true;
  };

  const handleSubmitSession = async (withGame2 = false) => {
    if (submitInFlight.current || uploadInFlight.current || !validateForm()) return;

    const payload: ProposeSessionRequest = {
      title: title.trim(),
      content: content.trim() || undefined,
      sourceUrl: sourceUrl.trim() || undefined,
      courseClassId: selectedCourseClassId!,
      questions: questions.map((q) => ({
        content: q.content.trim(),
        mediaUrls: q.mediaUrls && q.mediaUrls.length > 0 ? q.mediaUrls : undefined,
        options: q.options.map((opt) => ({
          key: opt.key,
          text: opt.text.trim(),
          isCorrect: opt.isCorrect,
          mediaUrl: opt.mediaUrl?.trim() || undefined,
        })),
        explanation: q.explanation?.trim() || undefined,
        topicId: q.topicId,
        difficulty: q.difficulty,
        llmGenerated: q.llmGenerated,
        confidence: q.confidence,
      })),
    };

    submitInFlight.current = true;
    // Preserve the latest input if the request fails, and stop the pending timer.
    draftAutosave.saveNow({ selectedCourseClassId, title, content, sourceUrl, questions });
    try {
      const urls = payload.questions.flatMap((question) => [
        ...(question.mediaUrls ?? []),
        ...question.options.flatMap((option) => option.mediaUrl ? [option.mediaUrl] : []),
      ]);
      if (urls.length > 0) {
        setVerifyingMedia(true);
        try {
          const missing = await mediaService.verifyMedias([...new Set(urls)]);
          if (missing.length > 0) {
            const affected = payload.questions.flatMap((question, index) =>
              question.mediaUrls?.some((url) => missing.includes(url))
              || question.options.some((option) => option.mediaUrl && missing.includes(option.mediaUrl)) ? [index + 1] : []);
            setSubmitError(`Vui lòng tải lại ảnh đã hết hạn hoặc bị thiếu ở câu ${affected.join(', ')}.`);
            return;
          }
        } finally {
          setVerifyingMedia(false);
        }
      }
      const sessionRes = await proposeMutation.mutateAsync(payload);

      let game2Result = false;
      let game2Error: string | undefined;
      if (withGame2 && sessionRes.sessionId) {
        try {
          await predictGame2Mutation.mutateAsync({
            sessionId: sessionRes.sessionId,
            predictedLlmCount,
            predictedHumanCount,
          });
          game2Result = true;
        } catch (error) {
          game2Error = getActionErrorMessage(error, 'Không thể gửi dự đoán Game 2.');
        }
      }

      draftAutosave.clear();

      setSuccessResponse({
        session: sessionRes,
        game2Predicted: game2Result,
        game2Error,
        predLlm: withGame2 ? predictedLlmCount : null,
        predHuman: withGame2 ? predictedHumanCount : null,
      });

      setIsGame2ModalOpen(false);
    } catch (error) {
      setSubmitError(getActionErrorMessage(error, 'Không thể nộp phiên đề xuất. Hãy thử lại.'));
    } finally {
      submitInFlight.current = false;
    }
  };


  return (
    <div className="space-y-6">
      {/* Draft Notification Banner */}
      {draftInfo && (
        <div className="bg-amber-50 dark:bg-amber-950/40 border border-amber-200 dark:border-amber-800/80 rounded-2xl p-4 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 shadow-xs">
          <div className="flex items-center gap-3">
            <RotateCcw className="w-5 h-5 text-amber-600 shrink-0" />
            <div className="text-xs">
              <span className="font-bold text-amber-900 dark:text-amber-200 block">
                Tìm thấy bản nháp phiên lưu từ phiên trước
              </span>
              <span className="text-amber-700 dark:text-amber-400">
                Lưu lúc: {draftInfo.updatedAt}
              </span>
              <ActionError message={draftError} />
            </div>
          </div>
          <div className="flex items-center gap-2 w-full sm:w-auto">
            <button
              type="button"
              onClick={handleRestoreDraft}
              disabled={Boolean(uploadingTarget)}
              className="flex-1 sm:flex-initial px-3.5 py-1.5 rounded-xl bg-amber-600 hover:bg-amber-700 text-white text-xs font-semibold shadow-xs transition-colors cursor-pointer"
            >
              Khôi phục nháp
            </button>
            <button
              type="button"
              onClick={handleDiscardDraft}
              className="flex-1 sm:flex-initial px-3 py-1.5 rounded-xl border border-amber-300 dark:border-amber-800 text-amber-800 dark:text-amber-300 hover:bg-amber-100 dark:hover:bg-amber-900/40 text-xs font-medium transition-colors cursor-pointer"
            >
              Bỏ qua
            </button>
          </div>
        </div>
      )}

      {/* Main Info Card */}
      <div className="rounded-2xl border border-border bg-card p-5 sm:p-6 shadow-xs space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border pb-4">
          <div>
            <h2 className="flex items-center gap-2 text-lg font-semibold">
              <BookOpen aria-hidden="true" className="size-5 text-academic" />
              <span>Thông tin phiên</span>
            </h2>
          </div>

          <div className="flex flex-wrap items-center gap-2" role="status" aria-label="Số câu hỏi theo nguồn">
            <Badge variant="outline" size="lg" className="min-h-9 border-primary/25 bg-primary/10 text-primary">
              <Bot aria-hidden="true" className="size-4" />
              <span>AI: {llmQuestionsCount}</span>
            </Badge>
            <Badge variant="outline" size="lg" className="min-h-9 bg-surface-subtle">
              <User aria-hidden="true" className="size-4" />
              <span>Tự soạn: {humanQuestionsCount}</span>
            </Badge>
          </div>
        </div>

        {/* Inputs */}
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
          {/* Course class dropdown */}
          <div className="min-w-0 space-y-1.5 lg:col-span-5">
            <label htmlFor="proposal-course-class" className="block text-sm font-medium">
              Lớp học phần tham gia *
            </label>
            <CustomSelect
              id="proposal-course-class"
              {...formError.inputProps('proposal-course-class')}
              value={selectedCourseClassId?.toString() ?? ''}
              onChange={(value) => {
                const nextId = value ? Number(value) : null;
                const nextSubject = courseClasses.find((item) => item.courseClassId === nextId)?.subjectId;
                if (nextSubject !== selectedCourseClass?.subjectId) {
                  setQuestions((items) => items.map((item) => ({ ...item, topicId: null })));
                }
                formError.clear('proposal-course-class');
                setRequestedCourseClassId(nextId);
              }}
              disabled={isLoadingCourseClasses || courseClassQuery.isError || !courseClasses.length}
              clearable={false}
              searchable={courseClasses.length > 5}
              placeholder={isLoadingCourseClasses
                ? 'Đang tải danh sách lớp học phần...'
                : courseClassQuery.isError
                  ? 'Không tải được lớp học phần'
                  : courseClasses.length ? 'Chọn lớp học phần' : 'Chưa có lớp học phần được phân bổ'}
              options={courseClasses.map((courseClass) => ({
                value: courseClass.courseClassId.toString(),
                label: `[${courseClass.subjectCode}] ${courseClass.subjectName} - ${courseClass.semesterName}`,
                badge: courseClass.classCode,
                subLabel: courseClass.canPropose ? 'Học kỳ hiện tại' : `Học kỳ ${courseClass.semesterName}`,
                icon: 'book',
                disabled: !courseClass.canPropose,
                disabledReason: !courseClass.canPropose
                  ? 'Lớp thuộc học kỳ cũ, chỉ hiển thị để đối chiếu'
                  : undefined,
              }))}
            />
            <ActionError id="proposal-course-class-error" message={formError.messageAt('proposal-course-class')} />
            {courseClassQuery.isError && (
              <Button variant="outline" className="min-h-11" onClick={() => void courseClassQuery.refetch()}>Tải lại lớp học phần</Button>
            )}
            {!isLoadingCourseClasses && !courseClassQuery.isError && !courseClasses.some((courseClass) => courseClass.canPropose) && (
              <p className="text-sm text-muted-foreground">Bạn cần tham gia một lớp của học kỳ hiện tại để nộp phiên.</p>
            )}
          </div>

          {/* Session Title */}
          <div className="space-y-1.5 lg:col-span-7">
            <label htmlFor="proposal-title" className="block text-sm font-medium">
              Tiêu đề phiên câu hỏi *
            </label>
            <Input
              id="proposal-title"
              {...formError.inputProps('proposal-title')}
              type="text"
              value={title}
              onChange={(e) => {
                formError.clear('proposal-title');
                setTitle(e.target.value);
              }}
              placeholder="VD: Trắc nghiệm Chương 3: Định tuyến mạng IP và BGP..."
              className="bg-background"
            />
            <ActionError id="proposal-title-error" message={formError.messageAt('proposal-title')} />
          </div>

          {/* Session Content / Note */}
          <div className="space-y-1.5 lg:col-span-8">
            <label htmlFor="proposal-note" className="block text-sm font-medium">
              Ghi chú gửi giảng viên
            </label>
            <Input
              id="proposal-note"
              type="text"
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder="VD: Tổng hợp các dạng bài tập thực hành trắc nghiệm có sơ đồ mạng..."
              className="bg-background"
            />
          </div>

          {/* Source URL */}
          <div className="space-y-1.5 lg:col-span-4">
            <label htmlFor="proposal-source" className="block text-sm font-medium">
              Nguồn tài liệu tham khảo (URL)
            </label>
            <Input
              id="proposal-source"
              type="text"
              value={sourceUrl}
              onChange={(e) => setSourceUrl(e.target.value)}
              placeholder="https://..."
              className="bg-background"
            />
          </div>
        </div>
      </div>

      {/* Questions Section */}
      <section aria-labelledby="proposal-questions" className="space-y-4">
        <h2 id="proposal-questions" tabIndex={-1} className="flex items-center gap-2 text-lg font-semibold">
          <PencilLine aria-hidden="true" className="size-5 text-academic" />
          Soạn câu hỏi
        </h2>
        <ActionError message={formError.messageAt('proposal-questions')} />
        <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_17rem]">
          <ProposalQuestionList
            questions={questions}
            ready={questionIssues.map((issue) => !issue)}
            activeIndex={qIndex}
            uploadingQuestionNumber={uploadingMedia ? uploadingMedia.index + 1 : undefined}
            failedUploadQuestionNumber={failedUpload && failedUpload.index !== qIndex && formError.messageAt(failedUpload.target)
              ? failedUpload.index + 1 : undefined}
            onSelect={openQuestion}
            onAdd={handleAddQuestion}
          />
          <section
              key={qIndex}
              id="proposal-editor"
              aria-labelledby="proposal-editor-heading"
              className="min-w-0 space-y-4 rounded-2xl border border-border bg-card p-4 sm:p-5 xl:col-start-1 xl:row-start-1"
          >
              {/* Question Card Header */}
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border pb-3">
                <h3 id="proposal-editor-heading" tabIndex={-1} className="flex items-baseline gap-1.5 rounded-sm text-base font-semibold focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-ring">
                  Câu {qIndex + 1}
                  <span className="text-sm font-medium text-muted-foreground">/ {questions.length}</span>
                </h3>

                <div className="flex items-center gap-2">
                  {/* LLM vs Human toggle */}
                  <Button
                    type="button"
                    variant="outline"
                    aria-label={q.llmGenerated
                      ? 'AI sinh ra. Đổi sang tự biên soạn'
                      : 'Tự biên soạn. Đổi sang AI sinh ra'}
                    onClick={() =>
                      handleUpdateQuestion(qIndex, 'llmGenerated', !q.llmGenerated)
                    }
                    className={cn(
                      'min-h-11 min-w-36',
                      q.llmGenerated && 'border-primary/30 bg-primary/10 text-primary hover:bg-primary/15 hover:text-primary dark:border-primary/30 dark:bg-primary/10 dark:hover:bg-primary/15'
                    )}
                  >
                    {q.llmGenerated ? (
                      <>
                        <Bot aria-hidden="true" />
                        <span>AI sinh ra</span>
                      </>
                    ) : (
                      <>
                        <User aria-hidden="true" />
                        <span>Tự biên soạn</span>
                      </>
                    )}
                  </Button>

                  {/* Delete question button */}
                  {questions.length > 1 && (
                    <Button
                      type="button"
                      id="proposal-delete-question"
                      variant="ghost"
                      size="icon"
                      aria-label={`Xóa câu ${qIndex + 1}`}
                      onClick={() => setDeleteIndex(qIndex)}
                      disabled={Boolean(uploadingTarget)}
                      className="size-11 text-muted-foreground hover:text-destructive"
                    >
                      <Trash2 aria-hidden="true" />
                    </Button>
                  )}
                </div>
              </div>

              {/* Question Content */}
              <div className="space-y-1.5">
                <label htmlFor={`proposal-question-${qIndex}`} className="block text-sm font-medium">
                  Nội dung đề bài *
                </label>
                <Textarea
                  id={`proposal-question-${qIndex}`}
                  {...formError.inputProps(`proposal-question-${qIndex}`)}
                  value={q.content}
                  onChange={(e) => handleUpdateQuestion(qIndex, 'content', e.target.value)}
                  rows={3}
                  placeholder="Nhập nội dung câu hỏi trắc nghiệm..."
                />
                <ActionError id={`proposal-question-${qIndex}-error`} message={formError.messageAt(`proposal-question-${qIndex}`)} />
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <QuestionTopicSelect subjectId={selectedCourseClass?.subjectId} value={q.topicId}
                  disabled={proposeMutation.isPending} onChange={(value) => handleUpdateQuestion(qIndex, 'topicId', value)} />
                <QuestionDifficultySelect label="Độ khó đề xuất" value={q.difficulty} disabled={proposeMutation.isPending}
                  onChange={(value) => handleUpdateQuestion(qIndex, 'difficulty', value)} />
              </div>

              {/* Question Media Attachments */}
              <div
                role="group"
                aria-labelledby={`question-media-${qIndex}`}
                className="space-y-2 rounded-xl border border-dashed border-input bg-surface-subtle px-3 py-2 sm:px-4"
              >
                <div className="flex items-center justify-between gap-2">
                  <span id={`question-media-${qIndex}`} className="flex min-w-0 items-center gap-2 text-sm font-medium">
                    <ImageIcon aria-hidden="true" className="size-4 shrink-0 text-muted-foreground" />
                    <span>Hình ảnh minh họa đề bài</span>
                  </span>
                  <label className="flex min-h-11 shrink-0 cursor-pointer items-center gap-1.5 rounded-xl px-3 text-sm font-semibold text-academic hover:bg-academic/10 focus-within:ring-2 focus-within:ring-ring has-disabled:cursor-not-allowed has-disabled:opacity-60">
                    <Plus aria-hidden="true" className="size-4" />
                    <span>Thêm ảnh</span>
                    <input
                      type="file"
                      accept="image/*"
                      disabled={Boolean(uploadingTarget)}
                      className="sr-only"
                      onChange={(e) => {
                        const file = e.target.files?.[0];
                        if (file) void handleUploadQuestionImage(qIndex, file);
                        e.target.value = '';
                      }}
                    />
                  </label>
                </div>

                <ActionError message={formError.messageAt(`q-${qIndex}`)} />
                {uploadingTarget === `q-${qIndex}` && (
                  <div role="status" className="flex items-center gap-2 rounded-lg bg-academic/10 p-2 text-xs text-academic">
                    <Loader2 aria-hidden="true" className="size-4 motion-safe:animate-spin" />
                    Đang tải ảnh đề bài…
                  </div>
                )}

                {q.mediaUrls && q.mediaUrls.length > 0 && (
                  <div className="flex gap-2 flex-wrap pt-1">
                    {q.mediaUrls.map((url, imgIdx) => (
                      <div key={imgIdx} className="relative">
                        <img
                          src={url}
                          alt="Ảnh đề bài"
                          className="w-20 h-20 object-cover rounded-xl border border-slate-200 dark:border-slate-700"
                        />
                        <button
                          type="button"
                          aria-label={`Gỡ ảnh đề bài ${imgIdx + 1}`}
                          onClick={() => updateQuestion(qIndex, (question) => ({
                            ...question,
                            mediaUrls: question.mediaUrls?.filter((_, i) => i !== imgIdx),
                          }))}
                          className="absolute right-1 top-1 flex size-8 cursor-pointer items-center justify-center rounded-full bg-background text-destructive shadow-xs hover:bg-muted focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
                        >
                          <X aria-hidden="true" className="size-4" />
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* Options */}
              <div id={`proposal-options-${qIndex}`} tabIndex={-1} className="space-y-2.5 border-t border-border pt-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="space-y-0.5">
                    <h4 className="text-sm font-semibold">Đáp án</h4>
                    <p className="text-xs text-muted-foreground">Chọn chữ cái để đánh dấu đáp án đúng. Có thể chọn nhiều đáp án.</p>
                  </div>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => handleAddOption(qIndex)}
                    className="min-h-11"
                  >
                    <Plus aria-hidden="true" />
                    <span>Thêm đáp án ({getOptionKey(q.options.length)})</span>
                  </Button>
                </div>

                <ActionError message={formError.messageAt(`proposal-options-${qIndex}`)} />
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  {q.options.map((opt, optIdx) => (
                    <div
                      key={opt.key}
                      className={cn(
                        'flex min-w-0 flex-col gap-2 rounded-xl border p-2.5 transition-colors',
                        opt.isCorrect
                          ? 'border-success/35 bg-success-soft'
                          : 'border-border bg-surface-subtle'
                      )}
                    >
                      <div className="flex items-center gap-2">
                        {/* Toggle correct answer */}
                        <button
                          type="button"
                          onClick={() => handleToggleCorrectOption(qIndex, opt.key)}
                          aria-label={`Đánh dấu đáp án ${opt.key} đúng`}
                          aria-pressed={opt.isCorrect}
                          className={cn(
                            'w-7 h-7 rounded-xl font-bold text-xs flex items-center justify-center shrink-0 cursor-pointer transition-all',
                            opt.isCorrect
                              ? 'bg-success text-background'
                              : 'bg-muted text-foreground hover:bg-input'
                          )}
                        >
                          {opt.isCorrect ? <Check aria-hidden="true" className="size-4" /> : opt.key}
                        </button>

                        {/* Option text */}
                        <input
                          type="text"
                          id={`proposal-option-${qIndex}-${opt.key}`}
                          aria-label={`Nội dung đáp án ${opt.key}`}
                          {...formError.inputProps(`proposal-option-${qIndex}-${opt.key}`)}
                          value={opt.text}
                          onChange={(e) =>
                            handleUpdateOptionText(qIndex, opt.key, e.target.value)
                          }
                          placeholder={`Nội dung đáp án ${opt.key}...`}
                          className="min-w-0 flex-1 rounded-sm border-none bg-transparent text-base text-foreground focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring md:text-sm"
                        />

                        {/* Upload image button */}
                        <label
                          title={`Tải ảnh cho đáp án ${opt.key}`}
                          className="shrink-0 cursor-pointer rounded-lg p-1.5 text-muted-foreground transition-colors hover:bg-muted hover:text-foreground focus-within:ring-2 focus-within:ring-ring has-disabled:cursor-not-allowed has-disabled:opacity-60"
                        >
                          {uploadingTarget === `opt-${qIndex}-${opt.key}` ? (
                            <Loader2 aria-hidden="true" className="size-4 text-academic motion-safe:animate-spin" />
                          ) : (
                            <ImageIcon aria-hidden="true" className="size-4" />
                          )}
                          <input
                            type="file"
                            accept="image/*"
                            aria-label={`Tải ảnh cho đáp án ${opt.key}`}
                            disabled={Boolean(uploadingTarget)}
                            className="sr-only"
                            onChange={(e) => {
                              const file = e.target.files?.[0];
                              if (file) void handleUploadOptionImage(qIndex, opt.key, file);
                              e.target.value = '';
                            }}
                          />
                        </label>

                        {/* Remove option button (if > 2 options) */}
                        {q.options.length > 2 && (
                          <button
                            type="button"
                            onClick={() => handleRemoveOption(qIndex, optIdx)}
                            disabled={Boolean(uploadingTarget)}
                            aria-label={`Xóa đáp án ${opt.key}`}
                            title={`Xóa đáp án ${opt.key}`}
                            className="shrink-0 cursor-pointer rounded-lg p-1.5 text-muted-foreground transition-colors hover:bg-muted hover:text-destructive disabled:cursor-not-allowed disabled:opacity-60"
                          >
                            <Trash2 aria-hidden="true" className="size-4" />
                          </button>
                        )}
                      </div>

                      {/* Option Image Preview thumbnail if present */}
                      <ActionError id={`proposal-option-${qIndex}-${opt.key}-error`} message={formError.messageAt(`proposal-option-${qIndex}-${opt.key}`)} />
                      <ActionError message={formError.messageAt(`opt-${qIndex}-${opt.key}`)} />
                      {opt.mediaUrl && (
                        <div className="flex items-center gap-2 pl-9 pt-0.5">
                          <div className="relative group/optimg">
                            <img
                              src={opt.mediaUrl}
                              alt={`Ảnh đáp án ${opt.key}`}
                              onClick={() => setZoomedImage(opt.mediaUrl!)}
                              className="w-14 h-14 object-cover rounded-xl border border-slate-200 dark:border-slate-700 cursor-zoom-in shadow-xs hover:opacity-90 transition-opacity"
                            />
                            <button
                              type="button"
                              onClick={() => handleRemoveOptionImage(qIndex, opt.key)}
                              title="Gỡ ảnh đáp án"
                              className="absolute -top-1.5 -right-1.5 w-5 h-5 bg-rose-600 text-white rounded-full flex items-center justify-center opacity-90 group-hover/optimg:opacity-100 shadow-xs cursor-pointer"
                            >
                              <X className="w-3 h-3" />
                            </button>
                          </div>
                          <span className="text-[11px] text-slate-400">
                            Đã đính kèm ảnh (Click để phóng to)
                          </span>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              </div>

              <div className="grid grid-cols-1 gap-4 pt-1 md:grid-cols-12 md:gap-y-1.5">
                {/* Author confidence score */}
                <div className="min-w-0 space-y-1.5 md:col-span-4 md:row-span-3 md:grid md:grid-rows-subgrid md:space-y-0">
                  <div className="flex min-h-6 items-center gap-1.5">
                    <label
                      htmlFor={`confidence-${qIndex}`}
                      className="text-sm font-medium"
                    >
                      Độ tự tin của bạn *
                    </label>
                    <span className="group relative inline-flex">
                      <button
                        type="button"
                        aria-label="Giải thích về điểm độ tự tin"
                        aria-describedby={`confidence-help-${qIndex}`}
                        className="inline-flex h-6 w-6 items-center justify-center rounded-full text-indigo-600 transition-colors hover:bg-indigo-50 focus:outline-none focus:ring-2 focus:ring-indigo-500/30 dark:text-indigo-400 dark:hover:bg-indigo-950/60"
                      >
                        <HelpCircle className="h-4 w-4" />
                      </button>
                      <span
                        id={`confidence-help-${qIndex}`}
                        role="tooltip"
                        className="pointer-events-none absolute bottom-full left-1/2 z-30 mb-2 hidden w-72 -translate-x-1/2 rounded-xl border border-slate-200 bg-white p-3 text-left text-[11px] font-normal leading-relaxed text-slate-600 shadow-xl group-hover:block group-focus-within:block dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
                      >
                        Tự chấm mức độ hay và chắc chắn của câu hỏi từ 0.00 đến 4.00.
                        Điểm này sẽ được so sánh với điểm trung bình do người làm câu hỏi đánh giá:
                        0 sai hoàn toàn, 1 có dấu hiệu LLM bịa, 2 người hỏi chưa nắm chắc,
                        3 kiến thức cơ bản, 4 câu hỏi hay.
                      </span>
                    </span>
                  </div>
                  <div className="relative">
                    <Input
                      id={`confidence-${qIndex}`}
                      aria-invalid={formError.inputProps(`confidence-${qIndex}`)['aria-invalid']}
                      type="number"
                      inputMode="decimal"
                      min="0"
                      max="4"
                      step="0.01"
                      required
                      value={q.confidence ?? ''}
                      onChange={(e) => handleUpdateQuestion(
                        qIndex,
                        'confidence',
                        e.target.value === '' ? undefined : Number(e.target.value)
                      )}
                      onBlur={(e) => {
                        if (e.target.value === '') return;
                        const normalized = Math.min(4, Math.max(0, Number(e.target.value)));
                        handleUpdateQuestion(qIndex, 'confidence', Math.round(normalized * 100) / 100);
                      }}
                      aria-describedby={formError.inputProps(`confidence-${qIndex}`)['aria-describedby'] ?? `confidence-range-${qIndex}`}
                      className="bg-background pr-12"
                    />
                    <span aria-hidden="true" className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-xs font-semibold text-muted-foreground">
                      / 4
                    </span>
                  </div>
                  <div className="space-y-1.5">
                    <p id={`confidence-range-${qIndex}`} className="text-xs text-muted-foreground">
                      Nhập số thập phân trong khoảng 0.00–4.00.
                    </p>
                    <ActionError id={`confidence-${qIndex}-error`} message={formError.messageAt(`confidence-${qIndex}`)} />
                  </div>
                </div>

                {/* Explanation */}
                <div className="min-w-0 space-y-1.5 md:col-span-8 md:row-span-3 md:grid md:grid-rows-subgrid md:space-y-0">
                  <label
                    htmlFor={`explanation-${qIndex}`}
                    className="flex min-h-6 items-center text-sm font-medium"
                  >
                    Giải thích đáp án chi tiết (nếu có)
                  </label>
                  <Input
                    id={`explanation-${qIndex}`}
                    type="text"
                    value={q.explanation || ''}
                    onChange={(e) =>
                      handleUpdateQuestion(qIndex, 'explanation', e.target.value)
                    }
                    placeholder="Giải thích vì sao đáp án được chọn là chính xác..."
                    className="bg-background"
                  />
                </div>
              </div>
              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-border pt-4">
                <Button variant="outline" className="min-h-11" disabled={qIndex === 0} onClick={() => openQuestion(qIndex - 1)}>
                  <ArrowLeft aria-hidden="true" /> Câu trước
                </Button>
                <Button variant="outline" className="min-h-11" disabled={qIndex === questions.length - 1} onClick={() => openQuestion(qIndex + 1)}>
                  Câu tiếp theo <ArrowRight aria-hidden="true" />
                </Button>
              </div>
          </section>
        </div>
      </section>

      {/* Submit Footer Bar */}
      <div className="flex flex-col justify-between gap-4 rounded-2xl border border-border bg-card p-5 sm:flex-row sm:items-center">
        <div className="space-y-1">
          <h2 className="text-lg font-semibold">Gửi xét duyệt</h2>
          <p className="text-sm text-muted-foreground">Mỗi phiên cần ít nhất 3 câu hỏi.</p>
          {!isGame2ModalOpen && <ActionError message={submitError} />}
        </div>

        <div className="flex w-full flex-wrap items-center gap-3 sm:w-auto">
          {/* Direct Submit */}
          <Button
            onClick={() => handleSubmitSession(false)}
            disabled={verifyingMedia || proposeMutation.isPending || Boolean(uploadingTarget) || isLoadingCourseClasses || courseClassQuery.isError}
            className="min-h-11"
          >
            {proposeMutation.isPending ? (
              <Loader2 aria-hidden="true" className="motion-safe:animate-spin" />
            ) : (
              <Send aria-hidden="true" />
            )}
            <span>{verifyingMedia ? 'Đang kiểm tra ảnh…' : proposeMutation.isPending ? 'Đang nộp…' : 'Nộp phiên'}</span>
          </Button>

          {/* Submit with Game 2 Prediction */}
          <Button
            variant="outline"
            onClick={() => {
              if (validateForm()) {
                setIsGame2ModalOpen(true);
              }
            }}
            disabled={verifyingMedia || proposeMutation.isPending || Boolean(uploadingTarget) || isLoadingCourseClasses || courseClassQuery.isError}
            className="min-h-11"
          >
            <Gamepad2 aria-hidden="true" />
            <span>Nộp và dự đoán</span>
          </Button>
        </div>
      </div>

      {/* Delete Question Modal */}
      {deleteIndex !== null && (
        <AlertDialog.Root open onOpenChange={(open) => {
          if (open) return;
          setDeleteIndex(null);
          setQuestionFocus({ target: 'proposal-delete-question' });
        }}>
          <AlertDialog.Portal>
            <AlertDialog.Backdrop className="fixed inset-0 z-60 bg-black/60" />
            <AlertDialog.Popup finalFocus={false} className="fixed inset-x-4 top-1/2 z-60 mx-auto max-w-sm -translate-y-1/2 space-y-4 rounded-2xl border border-border bg-card p-5 shadow-xl">
              <AlertDialog.Title className="text-lg font-semibold">Xóa câu {deleteIndex + 1}?</AlertDialog.Title>
              <AlertDialog.Description className="text-sm text-muted-foreground">
                Đề bài, đáp án và ảnh của câu này sẽ bị xóa khỏi phiên đề xuất.
              </AlertDialog.Description>
              <div className="flex justify-end gap-2">
                <AlertDialog.Close render={<Button variant="outline" className="min-h-11" />}>Hủy</AlertDialog.Close>
                <Button variant="destructive" className="min-h-11" onClick={handleConfirmDelete}>Xóa câu hỏi</Button>
              </div>
            </AlertDialog.Popup>
          </AlertDialog.Portal>
        </AlertDialog.Root>
      )}

      {/* Game 2 Prediction Modal */}
      {isGame2ModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs">
          <div className="rounded-2xl border border-border bg-card p-6 sm:p-7 max-w-md w-full shadow-2xl space-y-4">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <div className="w-10 h-10 rounded-2xl bg-amber-100 dark:bg-amber-950/60 text-amber-600 flex items-center justify-center">
                  <Gamepad2 className="w-6 h-6" />
                </div>
                <div>
                  <h4 className="text-base font-bold text-foreground">
                    Mini-game 2: Dự đoán kết quả duyệt
                  </h4>
                  <p className="text-[11px] text-slate-500">
                    Dự đoán chính xác để nhận thêm điểm thưởng và danh hiệu
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setIsGame2ModalOpen(false)}
                className="p-1 rounded-lg text-slate-400"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <ActionError message={submitError} />
            <div className="space-y-4 bg-surface-subtle p-4 rounded-2xl border border-border text-xs">
              <div>
                <label className="block font-semibold text-foreground mb-1">
                  Số câu do AI (LLM) được duyệt (Max: {llmQuestionsCount})
                </label>
                <input
                  type="number"
                  min={0}
                  max={llmQuestionsCount}
                  value={predictedLlmCount}
                  onChange={(e) => setPredictedLlmCount(Number(e.target.value))}
                  className="w-full px-3 py-2 bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-700 rounded-xl"
                />
              </div>

              <div>
                <label className="block font-semibold text-foreground mb-1">
                  Số câu tự biên soạn được duyệt (Max: {humanQuestionsCount})
                </label>
                <input
                  type="number"
                  min={0}
                  max={humanQuestionsCount}
                  value={predictedHumanCount}
                  onChange={(e) => setPredictedHumanCount(Number(e.target.value))}
                  className="w-full px-3 py-2 bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-700 rounded-xl"
                />
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setIsGame2ModalOpen(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 dark:border-slate-700 text-xs font-semibold"
              >
                Bỏ qua dự đoán
              </button>
              <button
                type="button"
                onClick={() => handleSubmitSession(true)}
                disabled={verifyingMedia || proposeMutation.isPending}
                className="px-5 py-2 rounded-xl bg-primary text-primary-foreground hover:bg-primary/85 text-xs font-bold shadow-xs cursor-pointer"
              >
                Xác nhận nộp & Đặt cược
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Success Modal */}
      {successResponse && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-xs">
          <div className="rounded-2xl border border-border bg-card p-6 sm:p-8 max-w-md w-full shadow-2xl text-center space-y-4">
            <div className="w-16 h-16 rounded-full bg-emerald-100 dark:bg-emerald-950/60 text-emerald-600 dark:text-emerald-400 flex items-center justify-center mx-auto">
              <CheckCircle2 className="w-9 h-9" />
            </div>

            <div>
              <h3 className="text-xl font-bold text-foreground">
                Đề Xuất Phiên Thành Công!
              </h3>
              <p className="text-xs text-slate-500 mt-1">
                Mã phiên:{' '}
                <strong className="font-mono text-academic">
                  {successResponse.session.sessionCode}
                </strong>
              </p>
            </div>

            <div className="bg-slate-50 dark:bg-slate-800/50 p-4 rounded-2xl text-xs space-y-2 text-left border border-border">
              <div className="flex justify-between">
                <span className="text-slate-500">Môn học:</span>
                <span className="font-bold text-slate-800 dark:text-slate-200">
                  {selectedCourseClass?.subjectName} ({selectedCourseClass?.subjectCode})
                  {selectedCourseClass ? ` - ${selectedCourseClass.semesterName}` : ''}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Tổng số câu:</span>
                <span className="font-bold text-slate-800 dark:text-slate-200">
                  {successResponse.session.questionCount} câu
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Trạng thái:</span>
                <span className="font-bold text-amber-600 dark:text-amber-400 bg-amber-50 dark:bg-amber-950/40 px-2 py-0.5 rounded">
                  {successResponse.session.status} (Chờ duyệt)
                </span>
              </div>
              <ActionError message={successResponse.game2Error} />
              {successResponse.game2Predicted && (
                <div className="pt-2 border-t border-slate-200 dark:border-slate-700 flex justify-between text-academic font-semibold">
                  <span>Dự đoán Game 2:</span>
                  <span>
                    LLM: {successResponse.predLlm ?? 0} | Tự soạn: {successResponse.predHuman ?? 0}
                  </span>
                </div>
              )}
            </div>

            <div className="flex gap-2 pt-2">
              <button
                type="button"
                onClick={() => {
                  setSuccessResponse(null);
                  setTitle('');
                  setContent('');
                  setSourceUrl('');
                  setQuestions([createEmptyQuestion()]);
                }}
                className="flex-1 py-2.5 border border-slate-200 dark:border-slate-700 rounded-2xl text-xs sm:text-sm font-semibold text-foreground hover:bg-slate-100 dark:hover:bg-slate-800 cursor-pointer"
              >
                Tạo phiên khác
              </button>

              <button
                type="button"
                onClick={() => {
                  setSuccessResponse(null);
                  if (onViewMySubmissions) {
                    onViewMySubmissions();
                  } else if (onSuccessNavigate) {
                    onSuccessNavigate();
                  }
                }}
                className="flex-1 py-2.5 bg-primary text-primary-foreground hover:bg-primary/85 rounded-2xl text-xs sm:text-sm font-bold shadow-md cursor-pointer"
              >
                Xem danh sách phiên
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Lightbox zoomed image */}
      {zoomedImage && (
        <div
          onClick={() => setZoomedImage(null)}
          className="fixed inset-0 z-60 bg-black/80 flex items-center justify-center p-4 cursor-zoom-out animate-in fade-in"
        >
          <img
            src={zoomedImage}
            alt="Zoomed"
            className="max-w-full max-h-full object-contain rounded-2xl shadow-2xl"
          />
        </div>
      )}
    </div>
  );
};
